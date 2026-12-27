package com.campus.bookmarket;

import com.campus.bookmarket.channel.logistics.LogisticsGateway;
import com.campus.bookmarket.channel.logistics.MockLogisticsGateway;
import com.campus.bookmarket.channel.payment.MockPaymentGateway;
import com.campus.bookmarket.channel.payment.PaymentGateway;
import com.campus.bookmarket.channel.storage.LocalObjectStorage;
import com.campus.bookmarket.common.BusinessException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.nio.file.Path;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** 渠道适配器单元测试：验签、时间窗、轨迹推进、存储路径安全 */
class ChannelAdapterTest {

    @TempDir
    Path tempDir;

    @Test
    void mockPaymentCallbackVerifiesSignature() {
        MockPaymentGateway gateway = new MockPaymentGateway();
        ReflectionTestUtils.setField(gateway, "secret", "unit-test-secret");
        ReflectionTestUtils.setField(gateway, "callbackWindowSeconds", 300L);
        ReflectionTestUtils.setField(gateway, "notifyBaseUrl", "http://localhost/notify");

        String body = "{\"paymentNo\":\"PAY1\",\"providerTradeNo\":\"T1\",\"amount\":\"20.00\",\"success\":true,\"status\":\"SUCCESS\"}";
        String timestamp = String.valueOf(Instant.now().getEpochSecond());
        String sign = gateway.signForTest(timestamp, body);

        PaymentGateway.PaymentCallback callback = gateway.parseCallback(body,
                Map.of("X-Channel-Timestamp", timestamp, "X-Channel-Signature", sign));
        assertThat(callback.paymentNo()).isEqualTo("PAY1");
        assertThat(callback.amount()).isEqualByComparingTo(new BigDecimal("20.00"));
        assertThat(callback.success()).isTrue();

        assertThatThrownBy(() -> gateway.parseCallback(body,
                Map.of("X-Channel-Timestamp", timestamp, "X-Channel-Signature", sign.substring(0, sign.length() - 2))))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("签名校验失败");

        String expired = String.valueOf(Instant.now().getEpochSecond() - 3600);
        String expiredSign = gateway.signForTest(expired, body);
        assertThatThrownBy(() -> gateway.parseCallback(body,
                Map.of("X-Channel-Timestamp", expired, "X-Channel-Signature", expiredSign)))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("重放");
    }

    @Test
    void mockPaymentCreatesUniqueProviderTradeNo() {
        MockPaymentGateway gateway = new MockPaymentGateway();
        ReflectionTestUtils.setField(gateway, "notifyBaseUrl", "http://localhost/notify");
        PaymentGateway.PaymentIntent intent = gateway.create(new PaymentGateway.PaymentCreateCommand(
                "PAY2", new BigDecimal("15.00"), "二手书", "http://cb", "127.0.0.1", 15));
        assertThat(intent.providerTradeNo()).startsWith("MOCKPAY");
        assertThat(intent.payUrl()).contains("PAY2");
    }

    @Test
    void mockLogisticsAdvancesTrackingOverTime() {
        MockLogisticsGateway gateway = new MockLogisticsGateway();
        ReflectionTestUtils.setField(gateway, "advanceMinutes", 0L);
        List<LogisticsGateway.TrackingEvent> initial = gateway.query(
                new LogisticsGateway.TrackingQuery("mock", "MOCK1", LocalDateTime.now()));
        assertThat(initial).hasSize(1);
        assertThat(initial.get(0).status()).isEqualTo("picked_up");

        ReflectionTestUtils.setField(gateway, "advanceMinutes", 1L);
        List<LogisticsGateway.TrackingEvent> later = gateway.query(
                new LogisticsGateway.TrackingQuery("mock", "MOCK1", LocalDateTime.now().minusMinutes(10)));
        assertThat(later).extracting(LogisticsGateway.TrackingEvent::status)
                .containsExactly("picked_up", "in_transit", "delivered");
    }

    @Test
    void localStorageRejectsPathTraversal() {
        LocalObjectStorage storage = new LocalObjectStorage();
        ReflectionTestUtils.setField(storage, "uploadDir", tempDir.toString());
        ReflectionTestUtils.setField(storage, "publicBaseUrl", "/uploads");
        assertThatThrownBy(() -> storage.put("../escape.png",
                new java.io.ByteArrayInputStream(new byte[]{1}), 1, "image/png"))
                .isInstanceOf(BusinessException.class);
    }
}
