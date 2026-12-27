package com.campus.bookmarket.channel.support;

import com.campus.bookmarket.common.BusinessException;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.HexFormat;
import java.util.Map;

/**
 * 回调签名工具：HMAC-SHA256(secret, timestamp + "\n" + rawBody)。
 * 真实渠道（微信支付 v3 / 支付宝）签名算法不同，在各自适配器内实现，
 * 但时间窗校验、常量时间比较、幂等约定保持一致。
 */
public final class HmacSigner {

    public static final String HEADER_TIMESTAMP = "X-Channel-Timestamp";
    public static final String HEADER_SIGNATURE = "X-Channel-Signature";

    private HmacSigner() {
    }

    public static String sign(String secret, String timestamp, String body) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            return HexFormat.of().formatHex(mac.doFinal((timestamp + "\n" + body).getBytes(StandardCharsets.UTF_8)));
        } catch (Exception e) {
            throw new IllegalStateException("HMAC 计算失败", e);
        }
    }

    public static void verify(String secret, String body, Map<String, String> headers, long windowSeconds) {
        String timestamp = header(headers, HEADER_TIMESTAMP);
        String signature = header(headers, HEADER_SIGNATURE);
        if (timestamp == null || signature == null) {
            throw new BusinessException(401, "回调缺少签名头");
        }
        long ts;
        try {
            ts = Long.parseLong(timestamp);
        } catch (NumberFormatException e) {
            throw new BusinessException(401, "回调时间戳非法");
        }
        long now = Instant.now().getEpochSecond();
        if (windowSeconds > 0 && Math.abs(now - ts) > windowSeconds) {
            throw new BusinessException(401, "回调时间戳超出允许窗口，疑似重放");
        }
        String expected = sign(secret, timestamp, body);
        if (!MessageDigest.isEqual(expected.getBytes(StandardCharsets.UTF_8),
                signature.getBytes(StandardCharsets.UTF_8))) {
            throw new BusinessException(401, "回调签名校验失败");
        }
    }

    private static String header(Map<String, String> headers, String name) {
        if (headers == null) {
            return null;
        }
        for (Map.Entry<String, String> entry : headers.entrySet()) {
            if (entry.getKey() != null && entry.getKey().equalsIgnoreCase(name)) {
                return entry.getValue();
            }
        }
        return null;
    }
}
