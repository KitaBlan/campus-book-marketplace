package com.campus.bookmarket.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.campus.bookmarket.channel.payment.PaymentGateway;
import com.campus.bookmarket.common.BusinessException;
import com.campus.bookmarket.entity.PaymentOrder;
import com.campus.bookmarket.entity.RefundOrder;
import com.campus.bookmarket.mapper.OrdersMapper;
import com.campus.bookmarket.mapper.PaymentOrderMapper;
import com.campus.bookmarket.mapper.RefundOrderMapper;
import com.campus.bookmarket.util.BizNo;
import io.micrometer.core.instrument.MeterRegistry;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class RefundService {

    private static final int MAX_RETRY = 3;

    private final RefundOrderMapper refundOrderMapper;
    private final PaymentOrderMapper paymentOrderMapper;
    private final OrdersMapper ordersMapper;
    private final NotificationService notificationService;
    private final MeterRegistry meterRegistry;
    private final TransactionTemplate transactionTemplate;
    private final List<PaymentGateway> gateways;

    private Map<String, PaymentGateway> gatewayMap;

    /** processing 超过该分钟数仍未回写结果，视为渠道结果未知，转人工对账。 */
    @Value("${app.payment.refund-processing-timeout-minutes:15}")
    private long processingTimeoutMinutes;

    private Map<String, PaymentGateway> gateways() {
        if (gatewayMap == null) {
            gatewayMap = gateways.stream().collect(Collectors.toMap(PaymentGateway::channel, Function.identity()));
        }
        return gatewayMap;
    }

    /**
     * 发起退款。对支付单加行锁，按累计已退金额（成功 + 处理中）校验，
     * 并用 (payment_id, after_sale_id) 唯一约束兜底，保证并发下不会超退。
     */
    @Transactional
    public RefundOrder refund(PaymentOrder reference, Long afterSaleId, BigDecimal amount, String reason) {
        if (reference == null) {
            throw new BusinessException(404, "支付单不存在");
        }
        if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new BusinessException("退款金额必须大于0");
        }
        PaymentOrder payment = paymentOrderMapper.selectForUpdate(reference.getId());
        if (payment == null) {
            throw new BusinessException(404, "支付单不存在");
        }
        if (!"success".equals(payment.getStatus()) && !"partial_refunded".equals(payment.getStatus())) {
            throw new BusinessException(409, "支付单当前状态不可退款");
        }
        // 存在待人工对账的退款：结果未知，额度冻结，禁止再发起任何退款（含自动退款）。
        if (refundOrderMapper.countNeedsReconcile(payment.getId()) > 0) {
            throw new BusinessException(409, "该支付单存在待对账退款，退款额度已冻结，请先完成人工对账");
        }
        if (amount.compareTo(payment.getAmount()) > 0) {
            throw new BusinessException("退款金额不能超过实付金额");
        }
        BigDecimal occupied = refundOrderMapper.sumOccupied(payment.getId());
        if (occupied.add(amount).compareTo(payment.getAmount()) > 0) {
            throw new BusinessException(409, "累计退款金额超过实付金额，已退 " + occupied.toPlainString() + " 元");
        }

        RefundOrder refund = afterSaleId == null ? null
                : refundOrderMapper.selectByPaymentAndAfterSale(payment.getId(), afterSaleId);
        if (refund != null) {
            if ("success".equals(refund.getStatus()) || "created".equals(refund.getStatus())) {
                return refund;
            }
            if ("failed".equals(refund.getStatus())) {
                refund.setStatus("created");
                refund.setAmount(amount);
                refund.setReason(reason);
                refund.setFailReason(null);
                refund.setRetryCount((refund.getRetryCount() == null ? 0 : refund.getRetryCount()) + 1);
                refund.setNextRetryAt(null);
                refundOrderMapper.updateById(refund);
            } else {
                throw new BusinessException(409, "退款单状态异常");
            }
        } else {
            refund = new RefundOrder();
            refund.setRefundNo(BizNo.next("REF"));
            refund.setPaymentId(payment.getId());
            refund.setOrderId(payment.getOrderId());
            refund.setAfterSaleId(afterSaleId);
            refund.setBuyerId(payment.getBuyerId());
            refund.setAmount(amount);
            refund.setReason(reason);
            refund.setStatus("created");
            refund.setRetryCount(0);
            refundOrderMapper.insert(refund);
        }

        PaymentGateway gateway = gateways().get(payment.getChannel());
        PaymentGateway.RefundResult result = gateway == null
                ? new PaymentGateway.RefundResult(false, null, "支付渠道不可用")
                : gateway.refund(new PaymentGateway.RefundCommand(
                        refund.getRefundNo(), payment.getPaymentNo(), payment.getProviderTradeNo(),
                        amount, reason));
        meterRegistry.counter("bookmarket.refund.channel_call", "scene", "refund").increment();

        if (result.success()) {
            refund.setStatus("success");
            refund.setProviderRefundNo(result.providerRefundNo());
            refund.setRefundedAt(LocalDateTime.now());
            refund.setFailReason(null);
            refund.setNextRetryAt(null);
            refundOrderMapper.updateById(refund);

            BigDecimal totalRefunded = occupied.add(amount);
            String paymentStatus = totalRefunded.compareTo(payment.getAmount()) >= 0
                    ? "refunded" : "partial_refunded";
            int rows = paymentOrderMapper.updateRefundStatus(payment.getId(), paymentStatus);
            if (rows == 0) {
                // 外部退款已成功，必须留下强告警；支付单状态需人工对账。
                log.error("refund_payment_status_conflict refundNo={} paymentNo={} targetStatus={}",
                        refund.getRefundNo(), payment.getPaymentNo(), paymentStatus);
                throw new BusinessException(500, "退款已提交，但支付单状态更新冲突，请联系客服对账");
            }
            notificationService.create(payment.getBuyerId(), "退款已原路退回",
                    "支付单 " + payment.getPaymentNo() + " 的退款 " + amount + " 元已提交渠道处理。",
                    "payment", payment.getOrderId());
            meterRegistry.counter("bookmarket.refund.success", "channel", payment.getChannel()).increment();
            log.info("refund_success refundNo={} paymentNo={} amount={} totalRefunded={}",
                    refund.getRefundNo(), payment.getPaymentNo(), amount, totalRefunded);
        } else {
            int retry = refund.getRetryCount() == null ? 0 : refund.getRetryCount();
            refund.setStatus("failed");
            refund.setFailReason(truncate(result.message()));
            refund.setRetryCount(retry + 1);
            refund.setNextRetryAt(LocalDateTime.now().plusMinutes(Math.min(60, 5L << Math.min(retry, 3))));
            refundOrderMapper.updateById(refund);
            meterRegistry.counter("bookmarket.refund.failed").increment();
            log.warn("refund_failed refundNo={} message={} retry={}", refund.getRefundNo(), result.message(), retry + 1);
        }
        return refund;
    }

    /**
     * 失败退款定时重试/补偿；每条退款单独立事务，避免整批持锁。
     * 多实例并发时通过“订单→支付单→退款单”行锁 + failed→processing 条件更新抢占，
     * 只有一个实例能真正调用渠道退款。
     */
    @Scheduled(fixedDelay = 300_000, initialDelay = 120_000)
    public void retryFailedRefunds() {
        List<RefundOrder> list;
        try {
            list = refundOrderMapper.selectRetryable(LocalDateTime.now(), MAX_RETRY, 50);
        } catch (Exception e) {
            log.error("refund_retry_scan_failed", e);
            return;
        }
        for (RefundOrder candidate : list) {
            try {
                transactionTemplate.executeWithoutResult(status -> retryOne(candidate.getId()));
            } catch (Exception e) {
                log.error("refund_retry_item_failed refundId={}", candidate.getId(), e);
            }
        }
    }

    /**
     * processing 卡单对账：超过阈值仍未回写结果说明渠道结果未知，
     * 只标记 needs_reconcile 交人工核对，绝不自动重复调用渠道退款。
     */
    @Scheduled(fixedDelay = 600_000, initialDelay = 180_000)
    public void reconcileStuckProcessingRefunds() {
        LocalDateTime cutoff = LocalDateTime.now().minusMinutes(Math.max(1, processingTimeoutMinutes));
        List<RefundOrder> stuck = refundOrderMapper.selectList(new LambdaQueryWrapper<RefundOrder>()
                .eq(RefundOrder::getStatus, "processing")
                .lt(RefundOrder::getUpdatedAt, cutoff)
                .orderByAsc(RefundOrder::getId)
                .last("LIMIT 100"));
        int marked = 0;
        for (RefundOrder refund : stuck) {
            int rows = refundOrderMapper.update(null, new LambdaUpdateWrapper<RefundOrder>()
                    .eq(RefundOrder::getId, refund.getId())
                    .eq(RefundOrder::getStatus, "processing")
                    .set(RefundOrder::getStatus, "needs_reconcile")
                    .set(RefundOrder::getFailReason, "processing_timeout_needs_reconcile")
                    .set(RefundOrder::getNextRetryAt, null));
            if (rows > 0) {
                marked++;
                log.warn("refund_processing_timeout refundNo={} paymentId={}",
                        refund.getRefundNo(), refund.getPaymentId());
            }
        }
        if (marked > 0) {
            meterRegistry.counter("bookmarket.refund.processing_timeout").increment(marked);
        }
    }

    /** 单条退款重试：所有状态在拿到锁后重新读取，绝不复用扫描时的快照。 */    private void retryOne(Long refundId) {
        RefundOrder snapshot = refundOrderMapper.selectById(refundId);
        if (snapshot == null || !"failed".equals(snapshot.getStatus())) {
            return;
        }
        // 统一锁顺序：订单 → 支付单 → 退款单，与支付回调/取消/超时保持一致。
        ordersMapper.selectForUpdate(snapshot.getOrderId());
        PaymentOrder payment = paymentOrderMapper.selectForUpdate(snapshot.getPaymentId());
        RefundOrder refund = refundOrderMapper.selectForUpdate(refundId);
        if (refund == null || !"failed".equals(refund.getStatus())) {
            // 其他实例已处理完成，直接跳过，避免二次出款。
            return;
        }
        if (payment == null) {
            stopRetry(refund, "支付单不存在，转人工处理");
            return;
        }
        if (!"success".equals(payment.getStatus()) && !"partial_refunded".equals(payment.getStatus())) {
            stopRetry(refund, "支付单当前状态不可退款，转人工处理");
            return;
        }
        if (refundOrderMapper.countNeedsReconcile(payment.getId()) > 0) {
            // 同一支付单已有结果未知的退款，重试可能二次出款；只停止并转人工对账。
            stopRetry(refund, "该支付单存在待对账退款，已停止自动重试，请先人工对账");
            return;
        }
        if (refundOrderMapper.markProcessingIfFailed(refundId) == 0) {
            return;
        }
        // 重试前按支付单行锁重新累计占用（排除自身），防止其他退款已把额度占满后仍二次出款。
        BigDecimal occupied = refundOrderMapper.sumOccupiedExcluding(payment.getId(), refundId);
        if (occupied.add(refund.getAmount()).compareTo(payment.getAmount()) > 0) {
            stopRetry(refund, "累计退款金额超过实付金额，已停止自动重试，转人工处理");
            log.error("refund_retry_exceeds_limit refundNo={} occupied={} amount={} paid={}",
                    refund.getRefundNo(), occupied, refund.getAmount(), payment.getAmount());
            return;
        }
        PaymentGateway gateway = gateways().get(payment.getChannel());
        PaymentGateway.RefundResult result = gateway == null
                ? new PaymentGateway.RefundResult(false, null, "支付渠道不可用")
                : gateway.refund(new PaymentGateway.RefundCommand(refund.getRefundNo(),
                payment.getPaymentNo(), payment.getProviderTradeNo(), refund.getAmount(), refund.getReason()));
        meterRegistry.counter("bookmarket.refund.channel_call", "scene", "retry").increment();
        if (result.success()) {
            refund.setStatus("success");
            refund.setProviderRefundNo(result.providerRefundNo());
            refund.setRefundedAt(LocalDateTime.now());
            refund.setFailReason(null);
            refund.setNextRetryAt(null);
            refundOrderMapper.updateById(refund);
            BigDecimal total = refundOrderMapper.sumOccupied(payment.getId());
            String status = total.compareTo(payment.getAmount()) >= 0 ? "refunded" : "partial_refunded";
            paymentOrderMapper.updateRefundStatus(payment.getId(), status);
            notificationService.create(payment.getBuyerId(), "退款已原路退回",
                    "支付单 " + payment.getPaymentNo() + " 的重试退款 " + refund.getAmount() + " 元已提交渠道处理。",
                    "payment", payment.getOrderId());
            meterRegistry.counter("bookmarket.refund.retry_success").increment();
            log.info("refund_retry_success refundNo={}", refund.getRefundNo());
        } else {
            int retry = refund.getRetryCount() == null ? 1 : refund.getRetryCount() + 1;
            refund.setStatus("failed");
            refund.setRetryCount(retry);
            refund.setFailReason(truncate(result.message()));
            refund.setNextRetryAt(retry >= MAX_RETRY ? null
                    : LocalDateTime.now().plusMinutes(Math.min(60, 5L << Math.min(retry, 3))));
            refundOrderMapper.updateById(refund);
        }
    }

    public RefundOrder byAfterSale(Long afterSaleId) {
        return refundOrderMapper.selectOne(new LambdaQueryWrapper<RefundOrder>()
                .eq(RefundOrder::getAfterSaleId, afterSaleId).orderByDesc(RefundOrder::getId).last("LIMIT 1"));
    }

    private void stopRetry(RefundOrder refund, String reason) {
        refundOrderMapper.update(null, new com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper<RefundOrder>()
                .eq(RefundOrder::getId, refund.getId())
                .set(RefundOrder::getStatus, "failed")
                .set(RefundOrder::getFailReason, reason)
                .set(RefundOrder::getNextRetryAt, null));
    }

    private String truncate(String value) {
        return value == null ? null : value.length() > 200 ? value.substring(0, 200) : value;
    }
}
