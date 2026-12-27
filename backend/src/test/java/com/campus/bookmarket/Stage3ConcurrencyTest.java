package com.campus.bookmarket;

import com.campus.bookmarket.channel.payment.MockPaymentGateway;
import com.campus.bookmarket.common.BusinessException;
import com.campus.bookmarket.dto.BookRequest;
import com.campus.bookmarket.dto.DeleteAccountRequest;
import com.campus.bookmarket.dto.OrderBatchRequest;
import com.campus.bookmarket.dto.OrderVO;
import com.campus.bookmarket.dto.PaymentVO;
import com.campus.bookmarket.dto.RealNameRequest;
import com.campus.bookmarket.entity.Book;
import com.campus.bookmarket.entity.Orders;
import com.campus.bookmarket.entity.PaymentOrder;
import com.campus.bookmarket.entity.User;
import com.campus.bookmarket.mapper.OrdersMapper;
import com.campus.bookmarket.mapper.RefundOrderMapper;
import com.campus.bookmarket.service.BookService;
import com.campus.bookmarket.service.OrderService;
import com.campus.bookmarket.service.PaymentService;
import com.campus.bookmarket.service.PrivacyService;
import com.campus.bookmarket.service.RefundService;
import com.campus.bookmarket.service.VerificationService;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

/** 阶段三：多实例退款重试、支付回调/超时锁顺序与并发一致性。 */
class Stage3ConcurrencyTest extends IntegrationTestSupport {

    @Autowired
    private OrderService orderService;
    @Autowired
    private BookService bookService;
    @Autowired
    private PaymentService paymentService;
    @Autowired
    private RefundService refundService;
    @Autowired
    private OrdersMapper ordersMapper;
    @Autowired
    private RefundOrderMapper refundOrderMapper;
    @Autowired
    private MockPaymentGateway mockPaymentGateway;
    @Autowired
    private MeterRegistry meterRegistry;
    @Autowired
    private PlatformTransactionManager transactionManager;
    @Autowired
    private PrivacyService privacyService;
    @Autowired
    private VerificationService verificationService;

    @Test
    void concurrentRetryRefundsCallsChannelOnlyOnce() throws Exception {
        OrderVO order = paidOrder("并发重试退款");
        PaymentOrder payment = paymentService.find(
                jdbc.queryForObject("SELECT payment_no FROM payment_order WHERE order_id=?", String.class,
                        order.getId()));
        jdbc.update("INSERT INTO refund_order(refund_no,payment_id,order_id,buyer_id,amount,reason,status,"
                        + "retry_count,next_retry_at,created_at,updated_at) VALUES(?,?,?,?,?,?,'failed',0,?,NOW(),NOW())",
                "REF-CONC-" + System.nanoTime(), payment.getId(), order.getId(), order.getBuyerId(),
                new BigDecimal("20.00"), "并发重试", LocalDateTime.now().minusMinutes(1));
        double before = channelCalls();

        List<Throwable> errors = runConcurrently(2, refundService::retryFailedRefunds);

        assertThat(errors).isEmpty();
        // 两个实例都触发重试，但只有一个真正调用渠道，累计不超退。
        assertThat(channelCalls() - before).isEqualTo(1.0);
        Map<String, Object> refund = jdbc.queryForMap(
                "SELECT status FROM refund_order WHERE payment_id=? ORDER BY id DESC LIMIT 1", payment.getId());
        assertThat(refund.get("status")).isEqualTo("success");
        assertThat(refundOrderMapper.sumOccupied(payment.getId())).isEqualByComparingTo("20.00");
        assertThat(paymentService.find(payment.getPaymentNo()).getStatus()).isEqualTo("refunded");
    }

    @Test
    void paymentCallbackAndTimeoutRaceHasNoErrors() throws Exception {
        User buyer = newUser("USER");
        User seller = newUser("USER");
        Book book = newBook(seller.getId(), "支付超时并发");
        OrderBatchRequest req = new OrderBatchRequest();
        req.setBookIds(List.of(book.getId()));
        OrderVO order = orderService.createBatch(buyer.getId(), req).get(0);
        PaymentVO payment = paymentService.create(buyer.getId(), order.getId(), "mock", "127.0.0.1");
        jdbc.update("UPDATE orders SET pay_deadline = ? WHERE id = ?",
                LocalDateTime.now().minusMinutes(1), order.getId());
        String body = "{\"paymentNo\":\"" + payment.getPaymentNo() + "\",\"providerTradeNo\":\""
                + payment.getProviderTradeNo() + "\",\"amount\":\"" + order.getAmount()
                + "\",\"success\":true,\"status\":\"SUCCESS\"}";
        String timestamp = String.valueOf(Instant.now().getEpochSecond());
        Map<String, String> headers = Map.of("X-Channel-Timestamp", timestamp,
                "X-Channel-Signature", mockPaymentGateway.signForTest(timestamp, body));

        List<Throwable> errors = runConcurrently(2,
                () -> paymentService.handleCallback("mock", body, headers),
                () -> orderService.timeoutScan());

        // 统一锁顺序后两条路径都能完成：回调先行则超时跳过；超时先行则回调自动退款。
        assertThat(errors).isEmpty();
        Orders latest = ordersMapper.selectById(order.getId());
        PaymentOrder dbPayment = paymentService.find(payment.getPaymentNo());
        String bookStatus = bookMapper.selectById(book.getId()).getStatus();
        if ("paid".equals(latest.getStatus())) {
            assertThat(dbPayment.getStatus()).isEqualTo("success");
            assertThat(bookStatus).isEqualTo("sold");
            assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM refund_order WHERE payment_id=?",
                    Integer.class, dbPayment.getId())).isZero();
        } else {
            assertThat(latest.getStatus()).isEqualTo("cancelled");
            assertThat(bookStatus).isEqualTo("approved");
            assertThat(dbPayment.getStatus()).isIn("closed", "refunded", "success");
            assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM refund_order WHERE payment_id=? "
                    + "AND status='success'", Integer.class, dbPayment.getId())).isEqualTo(1);
        }
    }

    @Test
    void cancelAndCallbackRaceHasNoLockErrors() throws Exception {
        User buyer = newUser("USER");
        User seller = newUser("USER");
        Book book = newBook(seller.getId(), "取消回调并发");
        OrderBatchRequest req = new OrderBatchRequest();
        req.setBookIds(List.of(book.getId()));
        OrderVO order = orderService.createBatch(buyer.getId(), req).get(0);
        PaymentVO payment = paymentService.create(buyer.getId(), order.getId(), "mock", "127.0.0.1");
        String body = "{\"paymentNo\":\"" + payment.getPaymentNo() + "\",\"providerTradeNo\":\""
                + payment.getProviderTradeNo() + "\",\"amount\":\"" + order.getAmount()
                + "\",\"success\":true,\"status\":\"SUCCESS\"}";
        String timestamp = String.valueOf(Instant.now().getEpochSecond());
        Map<String, String> headers = Map.of("X-Channel-Timestamp", timestamp,
                "X-Channel-Signature", mockPaymentGateway.signForTest(timestamp, body));

        List<Throwable> errors = runConcurrently(2,
                () -> orderService.cancel(buyer.getId(), order.getId(), "并发取消"),
                () -> paymentService.handleCallback("mock", body, headers));

        // 允许“订单已支付不能取消”这类业务冲突，但不允许死锁/锁等待超时等基础设施异常。
        assertThat(errors).allSatisfy(e -> assertThat(e.getClass().getName())
                .doesNotContain("Deadlock", "CannotAcquireLock", "PessimisticLocking", "Timeout"));
        Orders latest = ordersMapper.selectById(order.getId());
        PaymentOrder dbPayment = paymentService.find(payment.getPaymentNo());
        if ("paid".equals(latest.getStatus())) {
            assertThat(dbPayment.getStatus()).isEqualTo("success");
            assertThat(bookMapper.selectById(book.getId()).getStatus()).isEqualTo("sold");
        } else {
            assertThat(latest.getStatus()).isEqualTo("cancelled");
            assertThat(bookMapper.selectById(book.getId()).getStatus()).isEqualTo("approved");
        }
    }

    @Test
    void accountDeletionAndPaymentCallbackRaceKeepsConsistentState() throws Exception {
        User buyer = newUser("USER");
        User seller = newUser("USER");
        Book book = newBook(seller.getId(), "注销支付并发");
        OrderBatchRequest req = new OrderBatchRequest();
        req.setBookIds(List.of(book.getId()));
        OrderVO order = orderService.createBatch(buyer.getId(), req).get(0);
        PaymentVO payment = paymentService.create(buyer.getId(), order.getId(), "mock", "127.0.0.1");
        String body = "{\"paymentNo\":\"" + payment.getPaymentNo() + "\",\"providerTradeNo\":\""
                + payment.getProviderTradeNo() + "\",\"amount\":\"" + order.getAmount()
                + "\",\"success\":true,\"status\":\"SUCCESS\"}";
        String timestamp = String.valueOf(Instant.now().getEpochSecond());
        Map<String, String> headers = Map.of("X-Channel-Timestamp", timestamp,
                "X-Channel-Signature", mockPaymentGateway.signForTest(timestamp, body));
        DeleteAccountRequest delete = new DeleteAccountRequest();
        delete.setPassword("Student@123");
        delete.setReason("并发注销");

        List<Throwable> errors = runConcurrently(2,
                () -> privacyService.deleteAccount(buyer.getId(), delete, "127.0.0.1"),
                () -> paymentService.handleCallback("mock", body, headers));

        // 注销与支付回调并发：只允许“有进行中订单不能注销”这类业务冲突，不允许锁异常。
        assertThat(errors).allSatisfy(e -> {
            assertThat(e).isInstanceOf(BusinessException.class);
            assertThat(e.getClass().getName()).doesNotContain("Deadlock", "CannotAcquireLock",
                    "PessimisticLocking", "Timeout");
        });
        Map<String, Object> userRow = jdbc.queryForMap("SELECT status, deleted FROM `user` WHERE id=?",
                buyer.getId());
        Orders latest = ordersMapper.selectById(order.getId());
        String paymentStatus = paymentService.find(payment.getPaymentNo()).getStatus();
        if (((Number) userRow.get("deleted")).intValue() == 1) {
            // 注销成功：待支付订单被取消，支付单关闭或已自动退款。
            assertThat(latest.getStatus()).isEqualTo("cancelled");
            assertThat(paymentStatus).isIn("closed", "refunded");
        } else {
            // 回调先行：订单已支付，注销被业务规则拒绝。
            assertThat(latest.getStatus()).isEqualTo("paid");
            assertThat(paymentStatus).isEqualTo("success");
        }
    }

    /**
     * 确定性窗口：注销事务在等待订单行锁时，支付回调先把订单置为 paid 并持有锁；
     * 锁释放后注销必须看到 paid 并回滚，而不是删号。
     */
    @Test
    void deleteAccountRejectsOrderPaidDuringLockWindow() throws Exception {
        User buyer = newUser("USER");
        User seller = newUser("USER");
        Book book = newBook(seller.getId(), "注销锁窗口");
        OrderBatchRequest req = new OrderBatchRequest();
        req.setBookIds(List.of(book.getId()));
        OrderVO order = orderService.createBatch(buyer.getId(), req).get(0);
        DeleteAccountRequest delete = new DeleteAccountRequest();
        delete.setPassword("Student@123");
        delete.setReason("锁窗口注销");

        TransactionTemplate tx = new TransactionTemplate(transactionManager);
        ExecutorService pool = Executors.newSingleThreadExecutor();
        try {
            var deleting = pool.submit(
                    () -> privacyService.deleteAccount(buyer.getId(), delete, "127.0.0.1"));
            tx.executeWithoutResult(status -> {
                // 模拟支付回调先拿到订单行锁并改为 paid，提交前持续持锁，注销只能等待。
                jdbc.update("UPDATE `orders` SET status='paid' WHERE id=?", order.getId());
                try {
                    Thread.sleep(800);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
            });

            Throwable failure = catchThrowable(() -> deleting.get(15, TimeUnit.SECONDS));
            assertThat(failure).isInstanceOf(java.util.concurrent.ExecutionException.class);
            assertThat(failure.getCause()).isInstanceOf(BusinessException.class)
                    .hasMessageContaining("进行中订单");
        } finally {
            pool.shutdownNow();
        }
        Map<String, Object> userRow = jdbc.queryForMap("SELECT deleted FROM `user` WHERE id=?", buyer.getId());
        assertThat(((Number) userRow.get("deleted")).intValue()).isZero();
        assertThat(ordersMapper.selectById(order.getId()).getStatus()).isEqualTo("paid");
    }

    /** 注销提交后，等待中的下单事务必须失败，且不产生任何订单。 */
    @Test
    void createOrderAfterAccountDeletedCommitsMustFail() throws Exception {
        User buyer = newUser("USER");
        User seller = newUser("USER");
        Book book = newBook(seller.getId(), "注销后下单");
        OrderBatchRequest req = new OrderBatchRequest();
        req.setBookIds(List.of(book.getId()));

        TransactionTemplate tx = new TransactionTemplate(transactionManager);
        ExecutorService pool = Executors.newSingleThreadExecutor();
        AtomicReference<Future<List<OrderVO>>> creating = new AtomicReference<>();
        try {
            tx.executeWithoutResult(status -> {
                // 模拟注销持锁并写入注销结果，提交前下单事务只能等待。
                jdbc.queryForMap("SELECT id FROM `user` WHERE id=? FOR UPDATE", buyer.getId());
                jdbc.update("UPDATE `user` SET status=0, deleted_at=NOW() WHERE id=?", buyer.getId());
                creating.set(pool.submit(() -> orderService.createBatch(buyer.getId(), req)));
                try {
                    Thread.sleep(600);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
                assertThat(creating.get().isDone()).isFalse();
            });

            Throwable failure = catchThrowable(() -> creating.get().get(15, TimeUnit.SECONDS));
            assertThat(failure).isInstanceOf(java.util.concurrent.ExecutionException.class);
            assertThat(failure.getCause()).isInstanceOf(BusinessException.class)
                    .hasMessageContaining("已注销");
        } finally {
            pool.shutdownNow();
        }
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM orders WHERE buyer_id=?",
                Integer.class, buyer.getId())).isZero();
        assertThat(jdbc.queryForObject("SELECT status FROM book WHERE id=?", String.class, book.getId()))
                .isEqualTo("approved");
    }

    /** 反向：下单事务先持 user 锁时，注销必须等待；锁释放后注销正常完成。 */
    @Test
    void deleteWaitsForOrderCreationLock() throws Exception {
        User buyer = newUser("USER");
        DeleteAccountRequest delete = new DeleteAccountRequest();
        delete.setPassword("Student@123");
        delete.setReason("并发注销");

        TransactionTemplate tx = new TransactionTemplate(transactionManager);
        ExecutorService pool = Executors.newSingleThreadExecutor();
        AtomicReference<Future<?>> deleting = new AtomicReference<>();
        try {
            tx.executeWithoutResult(status -> {
                // 模拟下单事务先锁住 user 行，之后提交注销只能等待，不能越过锁继续清理。
                jdbc.queryForMap("SELECT id FROM `user` WHERE id=? FOR UPDATE", buyer.getId());
                deleting.set(pool.submit(() -> privacyService.deleteAccount(buyer.getId(), delete, "127.0.0.1")));
                try {
                    Thread.sleep(800);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
                assertThat(deleting.get().isDone()).isFalse();
            });

            assertThat(catchThrowable(() -> deleting.get().get(15, TimeUnit.SECONDS))).isNull();
        } finally {
            pool.shutdownNow();
        }
        Map<String, Object> row = jdbc.queryForMap(
                "SELECT status, deleted_at FROM `user` WHERE id=?", buyer.getId());
        assertThat(((Number) row.get("status")).intValue()).isZero();
        assertThat(row.get("deleted_at")).isNotNull();
    }

    /** 卖家注销提交后，等待中的买家下单必须失败：不产生订单，书籍仍保持可售。 */
    @Test
    void createOrderAfterSellerDeletedCommitsMustFail() throws Exception {
        User buyer = newUser("USER");
        User seller = newUser("USER");
        Book book = newBook(seller.getId(), "卖家注销后下单");
        OrderBatchRequest req = new OrderBatchRequest();
        req.setBookIds(List.of(book.getId()));

        TransactionTemplate tx = new TransactionTemplate(transactionManager);
        ExecutorService pool = Executors.newSingleThreadExecutor();
        AtomicReference<Future<List<OrderVO>>> creating = new AtomicReference<>();
        try {
            tx.executeWithoutResult(status -> {
                // 模拟卖家注销持锁并写入注销结果，提交前下单事务只能等待。
                jdbc.queryForMap("SELECT id FROM `user` WHERE id=? FOR UPDATE", seller.getId());
                jdbc.update("UPDATE `user` SET status=0, deleted_at=NOW() WHERE id=?", seller.getId());
                creating.set(pool.submit(() -> orderService.createBatch(buyer.getId(), req)));
                try {
                    Thread.sleep(600);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
                assertThat(creating.get().isDone()).isFalse();
            });

            Throwable failure = catchThrowable(() -> creating.get().get(15, TimeUnit.SECONDS));
            assertThat(failure).isInstanceOf(java.util.concurrent.ExecutionException.class);
            assertThat(failure.getCause()).isInstanceOf(BusinessException.class)
                    .hasMessageContaining("已注销");
        } finally {
            pool.shutdownNow();
        }
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM orders WHERE buyer_id=?",
                Integer.class, buyer.getId())).isZero();
        assertThat(jdbc.queryForObject("SELECT status FROM book WHERE id=?", String.class, book.getId()))
                .isEqualTo("approved");
    }

    /** 卖家注销提交后，等待中的发布必须失败且不产生新书。 */
    @Test
    void publishAfterSellerDeletedCommitsMustFail() throws Exception {
        User seller = newUser("USER");
        BookRequest req = new BookRequest();
        req.setTitle("注销后发布");
        req.setAuthor("作者");
        req.setIsbn("9787111111112");
        req.setPublisher("出版社");
        req.setMajor("计算机");
        req.setCourse("课程");
        req.setOriginalPrice(new BigDecimal("59.00"));
        req.setPrice(new BigDecimal("20.00"));
        req.setConditionLevel(4);
        req.setCategoryId(seedCategory());
        req.setDescription("九成新");

        TransactionTemplate tx = new TransactionTemplate(transactionManager);
        ExecutorService pool = Executors.newSingleThreadExecutor();
        AtomicReference<Future<Long>> publishing = new AtomicReference<>();
        try {
            tx.executeWithoutResult(status -> {
                jdbc.queryForMap("SELECT id FROM `user` WHERE id=? FOR UPDATE", seller.getId());
                jdbc.update("UPDATE `user` SET status=0, deleted_at=NOW() WHERE id=?", seller.getId());
                publishing.set(pool.submit(() -> bookService.publish(seller.getId(), req)));
                try {
                    Thread.sleep(600);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
                assertThat(publishing.get().isDone()).isFalse();
            });

            Throwable failure = catchThrowable(() -> publishing.get().get(15, TimeUnit.SECONDS));
            assertThat(failure).isInstanceOf(java.util.concurrent.ExecutionException.class);
            assertThat(failure.getCause()).isInstanceOf(BusinessException.class)
                    .hasMessageContaining("已注销");
        } finally {
            pool.shutdownNow();
        }
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM book WHERE seller_id=?",
                Integer.class, seller.getId())).isZero();
    }

    /** 卖家注销提交后，等待中的审核通过必须失败，书籍置为下架而不是 approved。 */
    @Test
    void auditApproveAfterSellerDeletedCommitsMustFailAndOffShelf() throws Exception {
        User admin = newUser("ADMIN");
        User seller = newUser("USER");
        Book book = newBook(seller.getId(), "注销卖家待审书");
        jdbc.update("UPDATE book SET status='pending' WHERE id=?", book.getId());

        TransactionTemplate tx = new TransactionTemplate(transactionManager);
        ExecutorService pool = Executors.newSingleThreadExecutor();
        AtomicReference<Future<?>> auditing = new AtomicReference<>();
        try {
            tx.executeWithoutResult(status -> {
                jdbc.queryForMap("SELECT id FROM `user` WHERE id=? FOR UPDATE", seller.getId());
                jdbc.update("UPDATE `user` SET status=0, deleted_at=NOW() WHERE id=?", seller.getId());
                auditing.set(pool.submit(() ->
                        bookService.audit(admin.getId(), book.getId(), "approve", null)));
                try {
                    Thread.sleep(600);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
                assertThat(auditing.get().isDone()).isFalse();
            });

            Throwable failure = catchThrowable(() -> auditing.get().get(15, TimeUnit.SECONDS));
            assertThat(failure).isInstanceOf(java.util.concurrent.ExecutionException.class);
            assertThat(failure.getCause()).isInstanceOf(BusinessException.class)
                    .hasMessageContaining("已注销");
        } finally {
            pool.shutdownNow();
        }
        assertThat(jdbc.queryForObject("SELECT status FROM book WHERE id=?", String.class, book.getId()))
                .isEqualTo("off_shelf");
    }

    /** 卖家注销提交后，等待中的重新上架必须失败，书籍保持 off_shelf。 */
    @Test
    void republishAfterSellerDeletedMustFail() throws Exception {
        User admin = newUser("ADMIN");
        User seller = newUser("USER");
        Book book = newBook(seller.getId(), "注销卖家已下架书");
        jdbc.update("UPDATE book SET status='off_shelf' WHERE id=?", book.getId());

        TransactionTemplate tx = new TransactionTemplate(transactionManager);
        ExecutorService pool = Executors.newSingleThreadExecutor();
        AtomicReference<Future<?>> auditing = new AtomicReference<>();
        try {
            tx.executeWithoutResult(status -> {
                jdbc.queryForMap("SELECT id FROM `user` WHERE id=? FOR UPDATE", seller.getId());
                jdbc.update("UPDATE `user` SET status=0, deleted_at=NOW() WHERE id=?", seller.getId());
                auditing.set(pool.submit(() ->
                        bookService.audit(admin.getId(), book.getId(), "republish", null)));
                try {
                    Thread.sleep(600);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
                assertThat(auditing.get().isDone()).isFalse();
            });

            Throwable failure = catchThrowable(() -> auditing.get().get(15, TimeUnit.SECONDS));
            assertThat(failure).isInstanceOf(java.util.concurrent.ExecutionException.class);
            assertThat(failure.getCause()).isInstanceOf(BusinessException.class)
                    .hasMessageContaining("已注销");
            assertThat(((BusinessException) failure.getCause()).getCode()).isEqualTo(409);
        } finally {
            pool.shutdownNow();
        }
        assertThat(jdbc.queryForObject("SELECT status FROM book WHERE id=?", String.class, book.getId()))
                .isEqualTo("off_shelf");
    }

    /** 已驳回的书籍在卖家注销后 republish 也必须失败并置为 off_shelf。 */
    @Test
    void republishRejectedBookAfterSellerDeletedMustFail() throws Exception {
        User admin = newUser("ADMIN");
        User seller = newUser("USER");
        Book book = newBook(seller.getId(), "注销卖家已驳回书");
        jdbc.update("UPDATE book SET status='rejected', reject_reason='内容不符' WHERE id=?", book.getId());

        TransactionTemplate tx = new TransactionTemplate(transactionManager);
        ExecutorService pool = Executors.newSingleThreadExecutor();
        AtomicReference<Future<?>> auditing = new AtomicReference<>();
        try {
            tx.executeWithoutResult(status -> {
                jdbc.queryForMap("SELECT id FROM `user` WHERE id=? FOR UPDATE", seller.getId());
                jdbc.update("UPDATE `user` SET status=0, deleted_at=NOW() WHERE id=?", seller.getId());
                auditing.set(pool.submit(() ->
                        bookService.audit(admin.getId(), book.getId(), "republish", null)));
                try {
                    Thread.sleep(600);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
                assertThat(auditing.get().isDone()).isFalse();
            });

            Throwable failure = catchThrowable(() -> auditing.get().get(15, TimeUnit.SECONDS));
            assertThat(failure).isInstanceOf(java.util.concurrent.ExecutionException.class);
            assertThat(failure.getCause()).isInstanceOf(BusinessException.class)
                    .hasMessageContaining("已注销");
            assertThat(((BusinessException) failure.getCause()).getCode()).isEqualTo(409);
        } finally {
            pool.shutdownNow();
        }
        assertThat(jdbc.queryForObject("SELECT status FROM book WHERE id=?", String.class, book.getId()))
                .isEqualTo("off_shelf");
    }

    @Test
    void concurrentRealNameSameIdOnlyOneAccountSucceeds() throws Exception {
        User first = newUser("USER");
        User second = newUser("USER");
        String idNo = "11010119900101123X";
        verificationService.sendSms(first.getPhone(), "realname", "127.0.0.1");
        verificationService.sendSms(second.getPhone(), "realname", "127.0.0.1");

        List<Throwable> errors = runConcurrently(2,
                () -> verificationService.submitRealName(first.getId(), realNameRequest(first.getPhone(), idNo)),
                () -> verificationService.submitRealName(second.getId(), realNameRequest(second.getPhone(), idNo)));

        // 同一证件并发认证：唯一索引兜底，只有一个账号绑定成功。
        assertThat(errors).hasSize(1);
        assertThat(errors.get(0)).isInstanceOf(BusinessException.class);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM real_name_verification WHERE status='verified'",
                Integer.class)).isEqualTo(1);
    }

    private RealNameRequest realNameRequest(String phone, String idNo) {
        RealNameRequest req = new RealNameRequest();
        req.setRealName("测试用户");
        req.setIdNo(idNo);
        req.setPhone(phone);
        req.setSmsCode("123456");
        return req;
    }

    private OrderVO paidOrder(String title) {
        User buyer = newUser("USER");
        User seller = newUser("USER");
        Book book = newBook(seller.getId(), title);
        OrderBatchRequest req = new OrderBatchRequest();
        req.setBookIds(List.of(book.getId()));
        OrderVO order = orderService.createBatch(buyer.getId(), req).get(0);
        PaymentVO payment = paymentService.create(buyer.getId(), order.getId(), "mock", "127.0.0.1");
        paymentService.markPaid(payment.getPaymentNo(), payment.getProviderTradeNo(), order.getAmount(), "{}");
        return order;
    }

    private double channelCalls() {
        Counter counter = meterRegistry.find("bookmarket.refund.channel_call")
                .tag("scene", "retry").counter();
        return counter == null ? 0 : counter.count();
    }

    private List<Throwable> runConcurrently(int threads, Runnable... tasks) throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        CountDownLatch start = new CountDownLatch(1);
        List<Throwable> errors = new ArrayList<>();
        for (Runnable task : tasks) {
            pool.submit(() -> {
                try {
                    start.await();
                    task.run();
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
        return errors;
    }

    /** 测试库 book_category 可能为空（迁移不写入分类），发布书籍需要二级分类，这里幂等插入一个根+子分类。 */
    private Integer seedCategory() {
        jdbc.update("INSERT IGNORE INTO book_category(id,name,parent_id,sort,status) VALUES(9000,'教材',0,1,1)");
        jdbc.update("INSERT IGNORE INTO book_category(id,name,parent_id,sort,status) VALUES(9001,'计算机',9000,1,1)");
        return 9001;
    }
}
