package com.campus.bookmarket.channel.sms;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.util.UUID;

/**
 * Mock 短信渠道：验证码打印到日志，固定验证码用于本地联调与自动化测试。
 * 生产环境必须切换为真实短信渠道，并移除固定验证码配置。
 */
@Slf4j
@Component
@ConditionalOnProperty(name = "app.channel.mode", havingValue = "mock", matchIfMissing = true)
public class MockSmsGateway implements SmsGateway {

    @Value("${app.channel.sms.mock.fixed-code:}")
    private String fixedCode;

    @Override
    public String provider() {
        return "mock";
    }

    @Override
    public SmsSendResult send(SmsMessage message) {
        // 不记录验证码、手机号明文；仅保留脱敏手机号与场景，便于排查。
        log.info("mock_sms_sent phone={} scene={} template={}",
                mask(message.phone()), message.scene(), message.templateId());
        return new SmsSendResult(true, "MOCKSMS-" + UUID.randomUUID().toString().substring(0, 8),
                "mock sms accepted");
    }

    /** Mock 模式下是否使用固定验证码（自动化测试可预测） */
    public String fixedCode() {
        return fixedCode;
    }

    private String mask(String phone) {
        if (phone == null || phone.length() < 7) {
            return phone;
        }
        return phone.substring(0, 3) + "****" + phone.substring(phone.length() - 4);
    }
}
