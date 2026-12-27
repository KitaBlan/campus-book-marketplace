package com.campus.bookmarket;

import com.campus.bookmarket.channel.payment.MockPaymentGateway;
import com.campus.bookmarket.common.BusinessException;
import com.campus.bookmarket.dto.OrderBatchRequest;
import com.campus.bookmarket.dto.OrderVO;
import com.campus.bookmarket.dto.PaymentVO;
import com.campus.bookmarket.entity.Book;
import com.campus.bookmarket.entity.Orders;
import com.campus.bookmarket.entity.PaymentOrder;
import com.campus.bookmarket.entity.RefundOrder;
import com.campus.bookmarket.entity.User;
import com.campus.bookmarket.mapper.OrdersMapper;
import com.campus.bookmarket.mapper.PaymentOrderMapper;
import com.campus.bookmarket.mapper.RefundOrderMapper;
import com.campus.bookmarket.service.OrderService;
import com.campus.bookmarket.service.PaymentService;
import com.campus.bookmarket.service.RefundService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** P0-03/04/05：并发回调、累计退款、超时竞态。 */
class P0HardeningTest extends IntegrationTestSupport {

    @Autowired
    private OrderService orderService;
    @Autowired
    private PaymentService paymentService;
    @Autowired
    private RefundService refundService;
    @Autowired
    private OrdersMapper ordersMapper;
    @Autowired
    private PaymentOrderMapper paymentOrderMapper;
    @Autowired
    private RefundOrderMapper refundOrderMapper;
    @Autowired
    private MockPaymentGateway mockPaymentGateway;

    @Test
    void concurrentPaymentCallbacksAreIdempotent() throws Exception {
        Scenario s = scenario("并发回调");
        PaymentVO payment = paymentService.create(s.buyer.getId(), s.order.getId(), "mock", "127.0.0.1");
        String body = callbackBody(payment.getPaymentNo(), payment.getProviderTradeNo(), "20.00", true);
        Map<String, String> headers = signedHeaders(body);

        int threads = 8;
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        CountDownLatch start = new CountDownLatch(1);
        List<Throwable> errors = new ArrayList<>();
        for (int i = 0; i < threads; i++) {
            pool.submit(() -> {
                try {
                    start.await();
                    paymentService.handleCallback("mock", body, headers);
                } catch (Throwable e) {
                    synchronized (errors) {
                        errors.add(e);
                    }
                }
            });
        }
        start.countDown();
        pool.shutdown();
        assertThat(pool.awaitTermination(30, TimeUnit.SECONDS)).isTrue();

        assertThat(errors).isEmpty();
        Orders order = ordersMapper.selectById(s.order.getId());
        PaymentOrder dbPayment = paymentService.find(payment.getPaymentNo());
        assertThat(order.getStatus()).isEqualTo("paid");
        assertThat(dbPayment.getStatus()).isEqualTo("success");
        assertThat(dbPayment.getVersion()).isEqualTo(2);
        assertThat(order.getVersion()).isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM refund_order WHERE payment_id = ?",
                Integer.class, dbPayment.getId())).isZero();
    }

    @Test
    void callbackRequiresAmountAndCannotOverwriteRefundedPayment() {
        Scenario s = scenario("回调校验");
        PaymentVO payment = paymentService.create(s.buyer.getId(), s.order.getId(), "mock", "127.0.0.1");
        String tradeNo = payment.getProviderTradeNo();

        String missingAmount = "{\"paymentNo\":\"" + payment.getPaymentNo()
                + "\",\"providerTradeNo\":\"" + tradeNo + "\",\"success\":true,\"status\":\"SUCCESS\"}";
        assertThatThrownBy(() -> paymentService.handleCallback("mock", missingAmount, signedHeaders(missingAmount)))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("金额");

        paymentService.markPaid(payment.getPaymentNo(), tradeNo, new BigDecimal("20.00"), "{}");
        PaymentOrder paid = paymentService.find(payment.getPaymentNo());
        jdbc.update("UPDATE payment_order SET status='refunded' WHERE id = ?", paid.getId());
        String replay = callbackBody(payment.getPaymentNo(), tradeNo, "20.00", true);
        assertThatThrownBy(() -> paymentService.handleCallback("mock", replay, signedHeaders(replay)))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("已退款");
        assertThat(paymentService.find(payment.getPaymentNo()).getStatus()).isEqualTo("refunded");
    }

    @Test
    void concurrentRefundCannotExceedCumulativePaidAmount() throws Exception {
        Scenario s = paidScenario("并发退款");
        PaymentOrder payment = paymentService.find(s.paymentNo);
        int threads = 2;
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        CountDownLatch start = new CountDownLatch(1);
        AtomicInteger success = new AtomicInteger();
        List<Throwable> errors = new ArrayList<>();
        for (int i = 0; i < threads; i++) {
            long afterSaleId = 9000L + i;
            pool.submit(() -> {
                try {
                    start.await();
                    refundService.refund(payment, afterSaleId, new BigDecimal("12.00"), "并发退款");
                    success.incrementAndGet();
                } catch (Throwable e) {
                    synchronized (errors) {
                        errors.add(e);
                    }
                }
            });
        }
        start.countDown();
        pool.shutdown();
        assertThat(pool.awaitTermination(30, TimeUnit.SECONDS)).isTrue();

        assertThat(success.get()).isEqualTo(1);
        assertThat(errors).hasSize(1);
        assertThat(errors.get(0)).isInstanceOf(BusinessException.class);
        BigDecimal refunded = refundOrderMapper.sumOccupied(payment.getId());
        assertThat(refunded).isEqualByComparingTo("12.00");
        assertThat(paymentService.find(payment.getPaymentNo()).getStatus()).isEqualTo("partial_refunded");
    }

    @Test
    void twoPartialRefundsCanReachFullRefund() {
        Scenario s = paidScenario("累计退款");
        PaymentOrder payment = paymentService.find(s.paymentNo);
        refundService.refund(payment, 8001L, new BigDecimal("12.00"), "第一笔");
        RefundOrder second = refundService.refund(payment, 8002L, new BigDecimal("8.00"), "第二笔");

        assertThat(second.getStatus()).isEqualTo("success");
        assertThat(refundOrderMapper.sumOccupied(payment.getId())).isEqualByComparingTo("20.00");
        assertThat(paymentService.find(payment.getPaymentNo()).getStatus()).isEqualTo("refunded");
        assertThatThrownBy(() -> refundService.refund(payment, 8003L, new BigDecimal("0.01"), "超退"))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("不可退款");
    }

    @Test
    void timeoutScanNeverCancelsPaidOrder() {
        Scenario s = paidScenario("超时保护");
        jdbc.update("UPDATE orders SET pay_deadline = ? WHERE id = ?",
                LocalDateTime.now().minusMinutes(5), s.orderId());

        orderService.timeoutScan();

        Orders order = ordersMapper.selectById(s.orderId());
        assertThat(order.getStatus()).isEqualTo("paid");
        assertThat(bookMapper.selectById(order.getBookId()).getStatus()).isEqualTo("sold");
        assertThat(paymentService.find(s.paymentNo).getStatus()).isEqualTo("success");
    }

    @Test
    void paymentAndTimeoutRaceKeepsOrderAndBookConsistent() throws Exception {
        Scenario s = scenario("支付超时竞态");
        PaymentVO payment = paymentService.create(s.buyer.getId(), s.order.getId(), "mock", "127.0.0.1");
        jdbc.update("UPDATE orders SET pay_deadline = ? WHERE id = ?",
                LocalDateTime.now().minusMinutes(1), s.order.getId());
        String body = callbackBody(payment.getPaymentNo(), payment.getProviderTradeNo(), "20.00", true);
        Map<String, String> headers = signedHeaders(body);

        ExecutorService pool = Executors.newFixedThreadPool(2);
        CountDownLatch start = new CountDownLatch(1);
        List<Throwable> errors = new ArrayList<>();
        pool.submit(() -> {
            try {
                start.await();
                paymentService.handleCallback("mock", body, headers);
            } catch (Throwable e) {
                synchronized (errors) {
                    errors.add(e);
                }
            }
        });
        pool.submit(() -> {
            try {
                start.await();
                orderService.timeoutScan();
            } catch (Throwable e) {
                synchronized (errors) {
                    errors.add(e);
                }
            }
        });
        start.countDown();
        pool.shutdown();
        assertThat(pool.awaitTermination(30, TimeUnit.SECONDS)).isTrue();

        // 支付回调与超时扫描统一锁顺序后两条路径都应正常结束，不允许吞掉任何异常。
        assertThat(errors).isEmpty();
        Orders order = ordersMapper.selectById(s.order.getId());
        String bookStatus = bookMapper.selectById(order.getBookId()).getStatus();
        assertThat(order.getStatus()).isIn("paid", "cancelled");
        if ("paid".equals(order.getStatus())) {
            assertThat(bookStatus).isEqualTo("sold");
        } else {
            assertThat(bookStatus).isEqualTo("approved");
            assertThat(order.getCloseReason()).isIn("timeout", "order_timeout", "order_cancelled");
        }
    }

    @Test
    void concurrentCreateReturnsSingleActivePayment() throws Exception {
        Scenario s = scenario("并发建支付单");
        int threads = 4;
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        CountDownLatch start = new CountDownLatch(1);
        List<String> paymentNos = java.util.Collections.synchronizedList(new ArrayList<>());
        List<Throwable> errors = new ArrayList<>();
        for (int i = 0; i < threads; i++) {
            pool.submit(() -> {
                try {
                    start.await();
                    PaymentVO vo = paymentService.create(s.buyer.getId(), s.order.getId(), "mock", "127.0.0.1");
                    paymentNos.add(vo.getPaymentNo());
                } catch (Throwable e) {
                    synchronized (errors) {
                        errors.add(e);
                    }
                }
            });
        }
        start.countDown();
        pool.shutdown();
        assertThat(pool.awaitTermination(30, TimeUnit.SECONDS)).isTrue();

        assertThat(errors).isEmpty();
        assertThat(paymentNos).hasSize(threads).containsOnly(paymentNos.get(0));
        Integer active = jdbc.queryForObject(
                "SELECT COUNT(*) FROM payment_order WHERE order_id=? AND status IN ('created','paying','success')",
                Integer.class, s.order.getId());
        assertThat(active).isEqualTo(1);
    }

    @Test
    void secondSuccessfulPaymentForPaidOrderIsAutoRefunded() {
        Scenario s = paidScenario("重复支付退款");
        PaymentOrder first = paymentService.find(s.paymentNo);
        // 模拟历史/异常场景：第一张支付单已退款，但订单仍为 paid，随后第二张支付单成功回调。
        jdbc.update("UPDATE payment_order SET status='refunded' WHERE id=?", first.getId());
        String secondNo = "PAY-SECOND-" + System.nanoTime();
        jdbc.update("INSERT INTO payment_order(payment_no,order_id,buyer_id,amount,channel,status,provider_trade_no,pay_url,expire_at,version,created_at,updated_at) "
                        + "VALUES(?,?,?,?,?,?,?,?,?,0,NOW(),NOW())",
                secondNo, s.order.getId(), s.buyer.getId(), s.order.getAmount(), "mock", "created",
                "MOCK-SECOND-" + System.nanoTime(), "/cashier", LocalDateTime.now().plusMinutes(10));

        paymentService.markPaid(secondNo, "MOCK-SECOND-" + System.nanoTime(), s.order.getAmount(), "{}");

        PaymentOrder second = paymentService.find(secondNo);
        assertThat(second.getStatus()).isEqualTo("refunded");
        Integer refunds = jdbc.queryForObject("SELECT COUNT(*) FROM refund_order WHERE payment_id=? AND status='success'",
                Integer.class, second.getId());
        assertThat(refunds).isEqualTo(1);
        assertThat(ordersMapper.selectById(s.order.getId()).getStatus()).isEqualTo("paid");
    }

    @Test
    void refundRetryRechecksCumulativeBeforeCallingGateway() {
        Scenario s = paidScenario("退款重试累计校验");
        PaymentOrder payment = paymentService.find(s.paymentNo);
        jdbc.update("INSERT INTO refund_order(refund_no,payment_id,order_id,buyer_id,amount,status,retry_count,created_at,updated_at) "
                + "VALUES(?,?,?,?,?,'success',0,NOW(),NOW())",
                "REF-OK-" + System.nanoTime(), payment.getId(), s.order.getId(), s.buyer.getId(), new BigDecimal("10.00"));
        jdbc.update("INSERT INTO refund_order(refund_no,payment_id,order_id,buyer_id,amount,status,retry_count,next_retry_at,created_at,updated_at) "
                + "VALUES(?,?,?,?,?,'failed',0,?,NOW(),NOW())",
                "REF-RETRY-" + System.nanoTime(), payment.getId(), s.order.getId(), s.buyer.getId(),
                new BigDecimal("15.00"), LocalDateTime.now().minusMinutes(1));

        refundService.retryFailedRefunds();

        Map<String, Object> retry = jdbc.queryForMap(
                "SELECT status,next_retry_at,fail_reason FROM refund_order WHERE payment_id=? AND amount=15.00",
                payment.getId());
        assertThat(retry.get("status")).isEqualTo("failed");
        assertThat(retry.get("next_retry_at")).isNull();
        assertThat(String.valueOf(retry.get("fail_reason"))).contains("累计退款");
        assertThat(paymentService.find(s.paymentNo).getStatus()).isEqualTo("success");
    }

    @Test
    void cancelAndPaymentCallbackRaceKeepsConsistentState() throws Exception {
        Scenario s = scenario("取消支付竞态");
        PaymentVO payment = paymentService.create(s.buyer.getId(), s.order.getId(), "mock", "127.0.0.1");
        String body = callbackBody(payment.getPaymentNo(), payment.getProviderTradeNo(), "20.00", true);
        Map<String, String> headers = signedHeaders(body);

        ExecutorService pool = Executors.newFixedThreadPool(2);
        CountDownLatch start = new CountDownLatch(1);
        List<Throwable> errors = new ArrayList<>();
        pool.submit(() -> {
            try {
                start.await();
                orderService.cancel(s.buyer.getId(), s.order.getId(), "并发取消");
            } catch (Throwable e) {
                synchronized (errors) {
                    errors.add(e);
                }
            }
        });
        pool.submit(() -> {
            try {
                start.await();
                paymentService.handleCallback("mock", body, headers);
            } catch (Throwable e) {
                synchronized (errors) {
                    errors.add(e);
                }
            }
        });
        start.countDown();
        pool.shutdown();
        assertThat(pool.awaitTermination(30, TimeUnit.SECONDS)).isTrue();

        assertThat(errors).allMatch(e -> e instanceof BusinessException);
        Orders order = ordersMapper.selectById(s.order.getId());
        PaymentOrder dbPayment = paymentService.find(payment.getPaymentNo());
        String bookStatus = bookMapper.selectById(order.getBookId()).getStatus();
        if ("paid".equals(order.getStatus())) {
            assertThat(dbPayment.getStatus()).isIn("success", "refunded");
            assertThat(bookStatus).isEqualTo("sold");
        } else {
            assertThat(order.getStatus()).isEqualTo("cancelled");
            assertThat(bookStatus).isEqualTo("approved");
            assertThat(dbPayment.getStatus()).isIn("closed", "refunded");
        }
    }

    private Scenario scenario(String title) {
        User buyer = newUser("USER");
        User seller = newUser("USER");
        Book book = newBook(seller.getId(), title);
        OrderBatchRequest req = new OrderBatchRequest();
        req.setBookIds(List.of(book.getId()));
        OrderVO order = orderService.createBatch(buyer.getId(), req).get(0);
        return new Scenario(buyer, seller, book, order, null, null);
    }

    private Scenario paidScenario(String title) {
        Scenario s = scenario(title);
        PaymentVO payment = paymentService.create(s.buyer.getId(), s.order.getId(), "mock", "127.0.0.1");
        paymentService.markPaid(payment.getPaymentNo(), payment.getProviderTradeNo(),
                s.order.getAmount(), "{}");
        return new Scenario(s.buyer, s.seller, s.book, s.order, payment.getPaymentNo(), null);
    }

    private String callbackBody(String paymentNo, String tradeNo, String amount, boolean success) {
        return "{\"paymentNo\":\"" + paymentNo + "\",\"providerTradeNo\":\"" + tradeNo
                + "\",\"amount\":\"" + amount + "\",\"success\":" + success + ",\"status\":\""
                + (success ? "SUCCESS" : "FAILED") + "\"}";
    }

    private Map<String, String> signedHeaders(String body) {
        String timestamp = String.valueOf(Instant.now().getEpochSecond());
        return Map.of("X-Channel-Timestamp", timestamp,
                "X-Channel-Signature", mockPaymentGateway.signForTest(timestamp, body));
    }

    private record Scenario(User buyer, User seller, Book book, OrderVO order,
                            String paymentNo, Long unused) {
        Long orderId() {
            return order.getId();
        }
    }
}
