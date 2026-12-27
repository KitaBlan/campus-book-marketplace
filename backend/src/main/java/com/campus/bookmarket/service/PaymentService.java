package com.campus.bookmarket.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.campus.bookmarket.channel.payment.PaymentGateway;
import com.campus.bookmarket.common.BusinessException;
import com.campus.bookmarket.dto.PaymentVO;
import com.campus.bookmarket.entity.Orders;
import com.campus.bookmarket.entity.PaymentOrder;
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

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class PaymentService {

    private final PaymentOrderMapper paymentOrderMapper;
    private final OrdersMapper ordersMapper;
    private final RefundService refundService;
    private final RefundOrderMapper refundOrderMapper;
    private final NotificationService notificationService;
    private final MeterRegistry meterRegistry;
    private final List<PaymentGateway> gateways;

    @Value("${app.payment.expire-minutes:15}")
    private long expireMinutes;

    @Value("${app.payment.default-channel:mock}")
    private String defaultChannel;

    private Map<String, PaymentGateway> gatewayMap;

    private Map<String, PaymentGateway> gateways() {
        if (gatewayMap == null) {
            gatewayMap = gateways.stream().collect(Collectors.toMap(PaymentGateway::channel, Function.identity()));
        }
        return gatewayMap;
    }

    /**
     * 创建（或复用）支付单。同一订单存在未过期的待支付单时直接返回，保证接口幂等。
     */
    @Transactional
    public PaymentVO create(Long buyerId, Long orderId, String channel, String clientIp) {
        // 与支付回调/取消保持统一锁顺序：先锁订单，再处理该订单的支付单。
        Orders order = ordersMapper.selectForUpdate(orderId);
        if (order == null) {
            throw new BusinessException(404, "订单不存在");
        }
        if (!order.getBuyerId().equals(buyerId)) {
            throw new BusinessException(403, "无权支付该订单");
        }
        if (!"pending".equals(order.getStatus())) {
            throw new BusinessException(409, "订单当前状态不可支付");
        }
        LocalDateTime now = LocalDateTime.now();
        if (order.getPayDeadline() != null && now.isAfter(order.getPayDeadline())) {
            throw new BusinessException(409, "订单已超时关闭，请重新下单");
        }
        String targetChannel = channel == null || channel.isBlank() ? defaultChannel : channel;
        PaymentGateway gateway = gateways().get(targetChannel);
        if (gateway == null) {
            throw new BusinessException(400, "暂不支持该支付渠道");
        }
        PaymentOrder existing = paymentOrderMapper.selectOne(new LambdaQueryWrapper<PaymentOrder>()
                .eq(PaymentOrder::getOrderId, orderId)
                .in(PaymentOrder::getStatus, "created", "paying")
                .orderByDesc(PaymentOrder::getId)
                .last("LIMIT 1"));
        if (existing != null && existing.getExpireAt().isAfter(now)) {
            return PaymentVO.from(existing);
        }
        if (existing != null) {
            closePayment(existing, "expired");
        }

        PaymentOrder payment = new PaymentOrder();
        payment.setPaymentNo(BizNo.next("PAY"));
        payment.setOrderId(order.getId());
        payment.setBuyerId(buyerId);
        payment.setAmount(order.getAmount());
        payment.setChannel(targetChannel);
        payment.setStatus("created");
        payment.setClientIp(clientIp);
        payment.setExpireAt(now.plusMinutes(expireMinutes));
        payment.setVersion(0);
        try {
            paymentOrderMapper.insert(payment);
        } catch (org.springframework.dao.DuplicateKeyException e) {
            // 唯一约束兜底：并发下另一请求已创建活跃支付单，直接复用。
            PaymentOrder active = paymentOrderMapper.selectOne(new LambdaQueryWrapper<PaymentOrder>()
                    .eq(PaymentOrder::getOrderId, orderId)
                    .in(PaymentOrder::getStatus, "created", "paying", "success")
                    .orderByDesc(PaymentOrder::getId)
                    .last("LIMIT 1"));
            if (active != null) {
                return PaymentVO.from(active);
            }
            throw new BusinessException(409, "订单已有处理中的支付单，请稍后重试");
        }
        try {
            PaymentGateway.PaymentIntent intent = gateway.create(new PaymentGateway.PaymentCreateCommand(
                    payment.getPaymentNo(), payment.getAmount(), "二手书订单 " + order.getOrderNo(),
                    "", clientIp, expireMinutes));
            payment.setProviderTradeNo(intent.providerTradeNo());
            payment.setPayUrl(intent.payUrl());
            paymentOrderMapper.updateById(payment);
        } catch (RuntimeException e) {
            // 渠道下单失败时释放占位，避免阻塞用户重试。
            paymentOrderMapper.deleteById(payment.getId());
            throw e;
        }
        meterRegistry.counter("bookmarket.payment.created", "channel", targetChannel).increment();
        log.info("payment_created paymentNo={} orderNo={} amount={} channel={}",
                payment.getPaymentNo(), order.getOrderNo(), payment.getAmount(), targetChannel);
        PaymentVO vo = PaymentVO.from(payment);
        vo.setOrderNo(order.getOrderNo());
        return vo;
    }

    /**
     * 渠道回调统一入口：先验签，再幂等入账。
     */
    @Transactional
    public void handleCallback(String channel, String rawBody, Map<String, String> headers) {
        PaymentGateway gateway = gateways().get(channel);
        if (gateway == null) {
            throw new BusinessException(404, "未知的支付渠道");
        }
        PaymentGateway.PaymentCallback callback = gateway.parseCallback(rawBody, headers);
        log.info("payment_callback channel={} paymentNo={} success={} rawStatus={}",
                channel, callback.paymentNo(), callback.success(), callback.rawStatus());
        if (!callback.success()) {
            PaymentOrder payment = find(callback.paymentNo());
            if (payment == null) {
                throw new BusinessException(404, "支付单不存在");
            }
            // 失败回调只允许未支付状态转 failed，不覆盖 success/refunded。
            int rows = paymentOrderMapper.markFailedIfUnpaid(payment.getId(),
                    truncate("渠道返回支付失败：" + callback.rawStatus(), 200), rawBody);
            if (rows > 0) {
                meterRegistry.counter("bookmarket.payment.failed", "channel", channel).increment();
            }
            return;
        }
        markPaid(callback.paymentNo(), callback.providerTradeNo(), callback.amount(), rawBody);
    }

    /**
     * 幂等的支付成功入账：支付单条件更新并检查影响行数，渠道交易号全局唯一；
     * 已退款/部分退款支付单禁止再次入账；订单状态条件更新，失败时自动原路退款。
     */
    @Transactional
    public PaymentOrder markPaid(String paymentNo, String providerTradeNo, BigDecimal amount, String rawPayload) {
        if (providerTradeNo == null || providerTradeNo.isBlank()) {
            throw new BusinessException(400, "支付回调缺少渠道交易号");
        }
        if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new BusinessException(400, "支付回调金额必填且必须大于0");
        }
        PaymentOrder bound = paymentOrderMapper.selectByProviderTradeNo(providerTradeNo);
        if (bound != null && !paymentNo.equals(bound.getPaymentNo())) {
            throw new BusinessException(409, "渠道交易号已绑定其他支付单");
        }
        PaymentOrder snapshot = paymentOrderMapper.selectOne(new LambdaQueryWrapper<PaymentOrder>()
                .eq(PaymentOrder::getPaymentNo, paymentNo));
        if (snapshot == null) {
            throw new BusinessException(404, "支付单不存在");
        }
        // 统一锁顺序：先锁订单，再锁支付单，和 create/cancel/timeout/注销保持一致，避免反向加锁死锁。
        Orders lockedOrder = ordersMapper.selectForUpdate(snapshot.getOrderId());
        if (lockedOrder == null) {
            throw new BusinessException(500, "支付单关联订单不存在");
        }
        PaymentOrder payment = paymentOrderMapper.selectByPaymentNoForUpdate(paymentNo);
        if (payment == null) {
            throw new BusinessException(404, "支付单不存在");
        }
        if (amount.compareTo(payment.getAmount()) != 0) {
            throw new BusinessException(400, "回调金额与支付单不一致");
        }
        if ("refunded".equals(payment.getStatus()) || "partial_refunded".equals(payment.getStatus())) {
            throw new BusinessException(409, "已退款支付单不能再次入账");
        }
        LocalDateTime now = LocalDateTime.now();
        if ("success".equals(payment.getStatus())) {
            if (!providerTradeNo.equals(payment.getProviderTradeNo())) {
                throw new BusinessException(409, "支付单已完成，渠道交易号不一致");
            }
            // 极端情况下支付成功但订单未置为已付款（进程中断），重复回调时补齐订单状态。
            reconcileOrder(payment, now);
            return payment;
        }
        int rows = paymentOrderMapper.markSuccessIfPayable(payment.getId(), providerTradeNo, now, rawPayload);
        if (rows == 0) {
            PaymentOrder latest = paymentOrderMapper.selectByPaymentNo(paymentNo);
            if (latest != null && "success".equals(latest.getStatus())
                    && providerTradeNo.equals(latest.getProviderTradeNo())) {
                reconcileOrder(latest, now);
                return latest;
            }
            throw new BusinessException(409, "支付单状态已变更，请勿重复回调");
        }
        payment.setStatus("success");
        payment.setProviderTradeNo(providerTradeNo);
        payment.setPaidAt(now);
        payment.setCallbackPayload(rawPayload);

        reconcileOrder(payment, now);
        meterRegistry.counter("bookmarket.payment.success", "channel", payment.getChannel()).increment();
        log.info("payment_success paymentNo={} amount={}", paymentNo, payment.getAmount());
        return payment;
    }

    private void reconcileOrder(PaymentOrder payment, LocalDateTime now) {
        Orders order = ordersMapper.selectById(payment.getOrderId());
        if (order == null) {
            log.error("payment_order_missing_order paymentNo={} orderId={}", payment.getPaymentNo(), payment.getOrderId());
            throw new BusinessException(500, "支付单关联订单不存在");
        }
        if (order.getPayPaymentNo() != null) {
            if (order.getPayPaymentNo().equals(payment.getPaymentNo())) {
                return;
            }
            // 同一订单的第二笔成功支付：钱已到账但订单已被另一支付单占用，自动原路退回。
            log.warn("duplicate_payment_success paymentNo={} paidBy={} orderNo={}",
                    payment.getPaymentNo(), order.getPayPaymentNo(), order.getOrderNo());
            if (blockedByNeedsReconcile(payment, "duplicate_success")) {
                return;
            }
            refundService.refund(payment, null, payment.getAmount(), "同一订单重复支付，自动退款");
            meterRegistry.counter("bookmarket.payment.duplicate_refund").increment();
            return;
        }
        if (!"pending".equals(order.getStatus())) {
            if ("paid".equals(order.getStatus())
                    || "shipped".equals(order.getStatus())
                    || "received".equals(order.getStatus())
                    || "completed".equals(order.getStatus())) {
                // 历史订单未记录入账支付单：首次回调认领，后续重复支付会被上面的分支退款。
                if (ordersMapper.bindPayPaymentIfNull(order.getId(), payment.getPaymentNo()) > 0) {
                    return;
                }
                Orders latest = ordersMapper.selectById(order.getId());
                if (latest != null && payment.getPaymentNo().equals(latest.getPayPaymentNo())) {
                    return;
                }
            }
            // 超时关单后才收到支付成功回调：钱已到账，自动原路退回。
            log.warn("payment_after_order_closed paymentNo={} orderStatus={}", payment.getPaymentNo(), order.getStatus());
            if (blockedByNeedsReconcile(payment, "order_closed")) {
                return;
            }
            refundService.refund(payment, null, payment.getAmount(), "订单已关闭后收到支付，自动退款");
            meterRegistry.counter("bookmarket.payment.auto_refund").increment();
            return;
        }
        int rows = ordersMapper.markPaidIfPending(order.getId(), now, payment.getPaymentNo());
        if (rows == 0) {
            Orders latest = ordersMapper.selectById(order.getId());
            if (latest != null && payment.getPaymentNo().equals(latest.getPayPaymentNo())) {
                return;
            }
            log.warn("payment_order_state_conflict paymentNo={} orderStatus={}",
                    payment.getPaymentNo(), latest == null ? "missing" : latest.getStatus());
            if (blockedByNeedsReconcile(payment, "order_conflict")) {
                return;
            }
            refundService.refund(payment, null, payment.getAmount(), "订单状态冲突，自动退款");
            return;
        }
        notificationService.create(order.getSellerId(), "订单已付款",
                "订单 " + order.getOrderNo() + " 买家已付款，请尽快发货或约定当面交易。", "order", order.getId());
        log.info("payment_order_marked_paid paymentNo={} orderNo={}", payment.getPaymentNo(), order.getOrderNo());
    }

    /**
     * 自动退款前检查该支付单是否有待对账退款：有则额度冻结，不自动退款，
     * 记录强告警 + 指标交人工处理（支付成功事实仍保留，不回滚回调）。
     */
    private boolean blockedByNeedsReconcile(PaymentOrder payment, String scene) {
        if (refundOrderMapper.countNeedsReconcile(payment.getId()) == 0) {
            return false;
        }
        log.error("payment_auto_refund_blocked_needs_reconcile paymentNo={} scene={}",
                payment.getPaymentNo(), scene);
        meterRegistry.counter("bookmarket.payment.auto_refund_blocked").increment();
        return true;
    }

    private String truncate(String value, int max) {
        return value == null ? null : value.length() > max ? value.substring(0, max) : value;
    }

    public PaymentOrder find(String paymentNo) {
        return paymentOrderMapper.selectOne(new LambdaQueryWrapper<PaymentOrder>()
                .eq(PaymentOrder::getPaymentNo, paymentNo));
    }

    public PaymentVO detail(Long userId, Long orderId) {
        PaymentOrder payment = paymentOrderMapper.selectOne(new LambdaQueryWrapper<PaymentOrder>()
                .eq(PaymentOrder::getOrderId, orderId).orderByDesc(PaymentOrder::getId).last("LIMIT 1"));
        if (payment == null) {
            throw new BusinessException(404, "支付单不存在");
        }
        if (!payment.getBuyerId().equals(userId)) {
            throw new BusinessException(403, "无权查看该支付单");
        }
        return PaymentVO.from(payment);
    }

    @Transactional
    public void closeByOrder(Long orderId, String reason) {
        List<PaymentOrder> list = paymentOrderMapper.selectList(new LambdaQueryWrapper<PaymentOrder>()
                .eq(PaymentOrder::getOrderId, orderId).in(PaymentOrder::getStatus, "created", "paying"));
        list.forEach(p -> closePayment(p, reason));
    }

    private void closePayment(PaymentOrder payment, String reason) {
        int rows = paymentOrderMapper.update(null, new LambdaUpdateWrapper<PaymentOrder>()
                .eq(PaymentOrder::getId, payment.getId())
                .in(PaymentOrder::getStatus, "created", "paying")
                .set(PaymentOrder::getStatus, "closed")
                .set(PaymentOrder::getClosedAt, LocalDateTime.now())
                .set(PaymentOrder::getFailReason, reason));
        if (rows > 0) {
            meterRegistry.counter("bookmarket.payment.closed", "reason", reason).increment();
        }
    }

    /** 每分钟关闭过期未支付单；订单关单由 OrderService 的超时任务负责 */
    @Scheduled(fixedDelay = 60_000, initialDelay = 30_000)
    public void scheduledCloseExpired() {
        try {
            int closed = closeExpired();
            if (closed > 0) {
                log.info("payment_expired_closed count={}", closed);
            }
        } catch (Exception e) {
            log.error("关闭过期支付单失败", e);
        }
    }

    @Transactional
    public int closeExpired() {
        List<PaymentOrder> expired = paymentOrderMapper.selectList(new LambdaQueryWrapper<PaymentOrder>()
                .in(PaymentOrder::getStatus, "created", "paying")
                .lt(PaymentOrder::getExpireAt, LocalDateTime.now())
                .last("LIMIT 200"));
        expired.forEach(p -> closePayment(p, "expired"));
        return expired.size();
    }
}
