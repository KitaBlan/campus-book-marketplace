package com.campus.bookmarket.channel.payment;

import com.campus.bookmarket.channel.support.HmacSigner;
import com.campus.bookmarket.common.BusinessException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Mock 支付渠道：本地即可完成下单-支付-回调-退款全流程。
 * 回调使用 HMAC-SHA256 验签，与真实渠道保持一致的安全约束。
 */
@Slf4j
@Component
@ConditionalOnProperty(name = "app.channel.mode", havingValue = "mock", matchIfMissing = true)
public class MockPaymentGateway implements PaymentGateway {

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Value("${app.channel.payment.mock.notify-base-url:http://localhost:8080/api/payments/callback/mock}")
    private String notifyBaseUrl;

    @Value("${app.channel.payment.mock.secret:}")
    private String secret;

    @jakarta.annotation.PostConstruct
    void initSecret() {
        if (secret == null || secret.isBlank()) {
            // 安全默认：未显式配置时每次启动生成随机密钥，避免使用仓库内公开默认值伪造回调。
            byte[] bytes = new byte[32];
            new java.security.SecureRandom().nextBytes(bytes);
            secret = java.util.Base64.getEncoder().encodeToString(bytes);
            log.warn("mock_payment_secret_missing generated ephemeral secret; set MOCK_PAY_SECRET only in demo/test");
        }
    }

    @Value("${app.payment.callback-window-seconds:300}")
    private long callbackWindowSeconds;

    @Override
    public String channel() {
        return "mock";
    }

    @Override
    public PaymentIntent create(PaymentCreateCommand command) {
        String providerTradeNo = "MOCKPAY" + System.currentTimeMillis()
                + ThreadLocalRandom.current().nextInt(1000, 9999);
        String payUrl = "/api/payments/mock/cashier?paymentNo=" + command.paymentNo();
        log.info("mock_payment_created paymentNo={} amount={} providerTradeNo={}",
                command.paymentNo(), command.amount(), providerTradeNo);
        return new PaymentIntent(providerTradeNo, payUrl, Map.of("notifyUrl", notifyBaseUrl));
    }

    @Override
    public PaymentCallback parseCallback(String rawBody, Map<String, String> headers) {
        HmacSigner.verify(secret, rawBody, headers, callbackWindowSeconds);
        try {
            JsonNode node = objectMapper.readTree(rawBody);
            String paymentNo = node.path("paymentNo").asText(null);
            if (paymentNo == null || paymentNo.isBlank()) {
                throw new BusinessException(400, "回调缺少支付单号");
            }
            String amountText = node.path("amount").isMissingNode() || node.path("amount").isNull()
                    ? null : node.path("amount").asText(null);
            return new PaymentCallback(
                    paymentNo,
                    node.path("providerTradeNo").asText(""),
                    amountText == null || amountText.isBlank() ? null : new BigDecimal(amountText),
                    node.path("success").asBoolean(false),
                    node.path("status").asText("UNKNOWN"),
                    node.path("message").asText(""));
        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            throw new BusinessException(400, "回调报文解析失败");
        }
    }

    @Override
    public RefundResult refund(RefundCommand command) {
        String providerRefundNo = "MOCKREF" + System.currentTimeMillis()
                + ThreadLocalRandom.current().nextInt(100, 999);
        log.info("mock_refund_success refundNo={} paymentNo={} amount={}",
                command.refundNo(), command.paymentNo(), command.amount());
        return new RefundResult(true, providerRefundNo, "mock refund accepted");
    }

    @Override
    public PaymentQueryResult query(String paymentNo) {
        return new PaymentQueryResult("UNKNOWN", UUID.randomUUID().toString(), BigDecimal.ZERO);
    }

    /** 供 Mock 收银台页面回调时构造签名，便于本地演示与自动化测试 */
    public String signForTest(String timestamp, String body) {
        return HmacSigner.sign(secret, timestamp, body);
    }
}
