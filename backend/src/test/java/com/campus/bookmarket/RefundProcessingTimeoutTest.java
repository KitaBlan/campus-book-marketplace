package com.campus.bookmarket;

import com.campus.bookmarket.common.BusinessException;
import com.campus.bookmarket.entity.PaymentOrder;
import com.campus.bookmarket.entity.User;
import com.campus.bookmarket.mapper.PaymentOrderMapper;
import com.campus.bookmarket.mapper.RefundOrderMapper;
import com.campus.bookmarket.service.RefundService;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** processing 退款卡单：超时只转人工对账，绝不自动重复调渠道；对账期间冻结退款额度。 */
class RefundProcessingTimeoutTest extends IntegrationTestSupport {

    @Autowired
    private RefundService refundService;
    @Autowired
    private MeterRegistry meterRegistry;
    @Autowired
    private RefundOrderMapper refundOrderMapper;
    @Autowired
    private PaymentOrderMapper paymentOrderMapper;

    @Test
    void stuckProcessingRefundIsMarkedForReconcileWithoutChannelCall() {
        User buyer = newUser("USER");
        jdbc.update("INSERT INTO refund_order(refund_no,payment_id,order_id,buyer_id,amount,status,"
                + "created_at,updated_at) VALUES('RF-STUCK-1',9001,9001,?,10,'processing',"
                + "NOW() - INTERVAL 1 HOUR,NOW() - INTERVAL 1 HOUR)", buyer.getId());
        jdbc.update("INSERT INTO refund_order(refund_no,payment_id,order_id,buyer_id,amount,status) "
                + "VALUES('RF-FRESH-1',9002,9002,?,10,'processing')", buyer.getId());
        double channelBefore = counter("bookmarket.refund.channel_call");
        double timeoutBefore = counter("bookmarket.refund.processing_timeout");

        refundService.reconcileStuckProcessingRefunds();

        assertThat(text("SELECT status FROM refund_order WHERE refund_no='RF-STUCK-1'"))
                .isEqualTo("needs_reconcile");
        assertThat(text("SELECT fail_reason FROM refund_order WHERE refund_no='RF-STUCK-1'"))
                .isEqualTo("processing_timeout_needs_reconcile");
        assertThat(jdbc.queryForObject("SELECT next_retry_at FROM refund_order WHERE refund_no='RF-STUCK-1'",
                Object.class)).isNull();
        // 未超时的新单保持 processing，不被误判。
        assertThat(text("SELECT status FROM refund_order WHERE refund_no='RF-FRESH-1'"))
                .isEqualTo("processing");
        // 只做状态标记，不产生任何渠道调用；对账指标递增。
        assertThat(counter("bookmarket.refund.channel_call")).isEqualTo(channelBefore);
        assertThat(counter("bookmarket.refund.processing_timeout")).isEqualTo(timeoutBefore + 1);
    }

    private double counter(String name) {
        Counter counter = meterRegistry.find(name).counter();
        return counter == null ? 0 : counter.count();
    }

    private String text(String sql) {
        return jdbc.queryForObject(sql, String.class);
    }

    /** 超时转对账后：金额计入占用，新退款被拒绝，支付单状态不变。 */
    @Test
    void needsReconcileFreezesQuotaAndBlocksNewRefund() {
        User buyer = newUser("USER");
        Long paymentId = insertSuccessPayment(buyer.getId(), "PAY-FREEZE-1", "30.00");
        jdbc.update("INSERT INTO refund_order(refund_no,payment_id,order_id,buyer_id,amount,status,"
                + "created_at,updated_at) VALUES('RF-FREEZE-1',?,9101,?,20,'processing',"
                + "NOW() - INTERVAL 1 HOUR,NOW() - INTERVAL 1 HOUR)", paymentId, buyer.getId());

        refundService.reconcileStuckProcessingRefunds();

        assertThat(text("SELECT status FROM refund_order WHERE refund_no='RF-FREEZE-1'"))
                .isEqualTo("needs_reconcile");
        // 待对账金额必须计入已占用，避免继续退导致累计超退。
        assertThat(refundOrderMapper.sumOccupied(paymentId)).isEqualByComparingTo("20");
        assertThat(refundOrderMapper.sumOccupiedExcluding(paymentId, -1L)).isEqualByComparingTo("20");

        PaymentOrder payment = paymentOrderMapper.selectById(paymentId);
        assertThatThrownBy(() -> refundService.refund(payment, 999L, new BigDecimal("5"), "对账期间新退款"))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("待对账");
        // 拒绝退款不改变支付单状态，也不产生新的退款单。
        assertThat(text("SELECT status FROM payment_order WHERE id=" + paymentId)).isEqualTo("success");
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM refund_order WHERE payment_id=?",
                Integer.class, paymentId)).isEqualTo(1);
    }

    /** 同一支付单已有待对账退款时，失败重试也必须停止并转人工。 */
    @Test
    void retryStopsWhenPaymentHasNeedsReconcile() {
        User buyer = newUser("USER");
        Long paymentId = insertSuccessPayment(buyer.getId(), "PAY-FREEZE-2", "30.00");
        jdbc.update("INSERT INTO refund_order(refund_no,payment_id,order_id,buyer_id,amount,status) "
                + "VALUES('RF-FREEZE-2',?,9102,?,10,'needs_reconcile')", paymentId, buyer.getId());
        jdbc.update("INSERT INTO refund_order(refund_no,payment_id,order_id,buyer_id,amount,status,retry_count) "
                + "VALUES('RF-RETRY-2',?,9102,?,5,'failed',0)", paymentId, buyer.getId());
        double channelBefore = counter("bookmarket.refund.channel_call");

        refundService.retryFailedRefunds();

        assertThat(text("SELECT status FROM refund_order WHERE refund_no='RF-RETRY-2'")).isEqualTo("failed");
        assertThat(text("SELECT fail_reason FROM refund_order WHERE refund_no='RF-RETRY-2'"))
                .contains("待对账");
        assertThat(jdbc.queryForObject("SELECT next_retry_at FROM refund_order WHERE refund_no='RF-RETRY-2'",
                Object.class)).isNull();
        assertThat(counter("bookmarket.refund.channel_call")).isEqualTo(channelBefore);
    }

    private Long insertSuccessPayment(Long buyerId, String paymentNo, String amount) {
        jdbc.update("INSERT INTO payment_order(payment_no,order_id,buyer_id,amount,channel,status,"
                        + "provider_trade_no,expire_at) VALUES(?,9100,?,?,'mock','success',?,NOW())",
                paymentNo, buyerId, new BigDecimal(amount), "TRADE-" + paymentNo);
        return jdbc.queryForObject("SELECT id FROM payment_order WHERE payment_no=?", Long.class, paymentNo);
    }
}
