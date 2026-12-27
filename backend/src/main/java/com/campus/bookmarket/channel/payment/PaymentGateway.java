package com.campus.bookmarket.channel.payment;

import java.math.BigDecimal;
import java.util.Map;

/**
 * 支付渠道适配器。切换真实渠道时新增实现并通过 app.channel.mode 选择，
 * 业务代码只依赖本接口。
 */
public interface PaymentGateway {

    /** 渠道标识，与 payment_order.channel 对应 */
    String channel();

    /** 创建支付，返回渠道交易号与收银台地址 */
    PaymentIntent create(PaymentCreateCommand command);

    /** 校验回调签名并解析为标准事件，验签失败必须抛出异常 */
    PaymentCallback parseCallback(String rawBody, Map<String, String> headers);

    /** 发起退款 */
    RefundResult refund(RefundCommand command);

    /** 主动查询支付结果，用于回调丢失时补偿 */
    PaymentQueryResult query(String paymentNo);

    record PaymentCreateCommand(String paymentNo, BigDecimal amount, String subject,
                                String notifyUrl, String clientIp, long expireMinutes) {
    }

    record PaymentIntent(String providerTradeNo, String payUrl, Map<String, String> extra) {
    }

    record PaymentCallback(String paymentNo, String providerTradeNo, BigDecimal amount,
                           boolean success, String rawStatus, String message) {
    }

    record RefundCommand(String refundNo, String paymentNo, String providerTradeNo,
                         BigDecimal amount, String reason) {
    }

    record RefundResult(boolean success, String providerRefundNo, String message) {
    }

    record PaymentQueryResult(String status, String providerTradeNo, BigDecimal amount) {
    }
}
