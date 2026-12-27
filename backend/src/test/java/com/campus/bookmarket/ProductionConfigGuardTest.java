package com.campus.bookmarket;

import com.campus.bookmarket.config.ProductionConfigGuard;
import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;

import static org.assertj.core.api.Assertions.assertThat;

/** P0-01/02：production 配置缺失 fail-fast；demo 默认值只告警。 */
class ProductionConfigGuardTest {

    @Test
    void productionWithDemoDefaultsFailsWithActionableErrors() {
        MockEnvironment env = baseProd();
        env.setProperty("app.jwt.secret", "demo-only-jwt-secret-do-not-use-in-production-2026-32bytes");
        env.setProperty("spring.datasource.password", "BookMarket@2026");
        ProductionConfigGuard.Result result = ProductionConfigGuard.validate(env);

        assertThat(result.ok()).isFalse();
        assertThat(result.errors()).anyMatch(e -> e.contains("JWT_SECRET"));
        assertThat(result.errors()).anyMatch(e -> e.contains("DB_PASSWORD"));
        assertThat(result.errors()).anyMatch(e -> e.contains("PAYMENT_PROVIDER"));
        assertThat(result.errors()).anyMatch(e -> e.contains("SMS_PROVIDER"));
        assertThat(result.errors()).anyMatch(e -> e.contains("REALNAME_PROVIDER"));
        assertThat(result.errors()).anyMatch(e -> e.contains("LOGISTICS_PROVIDER"));
        assertThat(result.errors()).anyMatch(e -> e.contains("STORAGE_PROVIDER"));
    }

    @Test
    void productionRejectsDemoSeedAndMockChannel() {
        MockEnvironment env = baseProd();
        env.setProperty("CHANNEL_MODE_PLACEHOLDER", "x");
        env.setProperty("app.channel.mode", "mock");
        env.setProperty("app.demo.enabled", "true");
        env.setProperty("spring.flyway.locations", "classpath:db/migration,classpath:db/seed");
        ProductionConfigGuard.Result result = ProductionConfigGuard.validate(env);

        assertThat(result.errors()).anyMatch(e -> e.contains("mock"));
        assertThat(result.errors()).anyMatch(e -> e.contains("demo seed"));
        assertThat(result.errors()).anyMatch(e -> e.contains("demo"));
    }

    @Test
    void fullyConfiguredProductionPasses() {
        MockEnvironment env = baseProd();
        env.setProperty("app.jwt.secret", "a-random-production-secret-with-more-than-32-bytes");
        env.setProperty("spring.datasource.password", "a-strong-db-password-2026");
        env.setProperty("app.privacy.id-hmac-secret", "Zm9vYmFyLWhmac-production-secret-2026-random-48bytes");
        env.setProperty("app.channel.mode", "production");
        env.setProperty("app.payment.default-channel", "wechat");
        env.setProperty("app.channel.payment.provider", "wechat");
        env.setProperty("app.channel.wechat.pay.app-id", "wx-app");
        env.setProperty("app.channel.wechat.pay.mch-id", "mch");
        env.setProperty("app.channel.wechat.pay.api-v3-key", "v3-key");
        env.setProperty("app.channel.wechat.pay.merchant-serial-no", "serial");
        env.setProperty("app.channel.wechat.pay.private-key-path", "/run/secrets/wechat.pem");
        env.setProperty("app.channel.sms.provider", "aliyun");
        env.setProperty("app.channel.sms.access-key-id", "sms-id");
        env.setProperty("app.channel.sms.access-key-secret", "sms-secret");
        env.setProperty("app.channel.sms.sign-name", "校园二手书");
        env.setProperty("app.channel.sms.template-code", "SMS_100");
        env.setProperty("app.channel.realname.provider", "aliyun");
        env.setProperty("app.channel.realname.access-key-id", "id-id");
        env.setProperty("app.channel.realname.access-key-secret", "id-secret");
        env.setProperty("app.channel.logistics.provider", "kuaidi100");
        env.setProperty("app.channel.kuaidi100.customer", "customer");
        env.setProperty("app.channel.kuaidi100.key", "key");
        env.setProperty("app.channel.storage.provider", "oss");
        env.setProperty("app.channel.aliyun.oss.endpoint", "oss-cn.example.com");
        env.setProperty("app.channel.aliyun.oss.bucket", "bucket");
        env.setProperty("app.channel.aliyun.oss.access-key-id", "oss-id");
        env.setProperty("app.channel.aliyun.oss.access-key-secret", "oss-secret");
        env.setProperty("app.channel.moderation.provider", "http");
        env.setProperty("app.channel.moderation.http.endpoint", "https://moderation.example.com/check");
        env.setProperty("app.channel.moderation.http.api-key", "moderation-api-key");
        env.setProperty("app.bootstrap-admin.enabled", "true");
        env.setProperty("app.bootstrap-admin.username", "ops-admin");
        env.setProperty("app.bootstrap-admin.password", "Strong-Admin-Pass-2026");
        env.setProperty("app.bootstrap-admin.phone", "13800009999");
        env.setProperty("app.cors.allowed-origins", "https://books.example.com");

        ProductionConfigGuard.Result result = ProductionConfigGuard.validate(env);
        assertThat(result.errors()).isEmpty();
    }

    @Test
    void demoDefaultsOnlyWarnInDemoProfile() {
        MockEnvironment env = new MockEnvironment();
        env.setActiveProfiles("demo");
        env.setProperty("app.jwt.secret", "demo-only-jwt-secret-do-not-use-in-production-2026-32bytes");
        env.setProperty("spring.datasource.password", "BookMarket@2026");
        env.setProperty("app.channel.mode", "mock");
        env.setProperty("app.channel.payment.mock.secret", "demo-mock-pay-secret");
        ProductionConfigGuard.Result result = ProductionConfigGuard.validate(env);
        assertThat(result.errors()).isEmpty();
        assertThat(result.warnings()).isNotEmpty();
    }

    @Test
    void productionRejectsFixedSmsCodeAndMockSecrets() {
        MockEnvironment env = baseProd();
        env.setProperty("app.channel.sms.mock.fixed-code", "123456");
        env.setProperty("app.channel.payment.mock.secret", "change-me-mock-pay");
        env.setProperty("app.channel.logistics.mock.secret", "change-me-mock-logistics");
        ProductionConfigGuard.Result result = ProductionConfigGuard.validate(env);

        assertThat(result.errors()).anyMatch(e -> e.contains("MOCK_SMS_CODE"));
        assertThat(result.errors()).anyMatch(e -> e.contains("MOCK_PAY_SECRET"));
        assertThat(result.errors()).anyMatch(e -> e.contains("MOCK_LOGISTICS_SECRET"));
    }

    @Test
    void defaultDeploymentRejectsFixedCodeOutsideDemoAndTest() {
        MockEnvironment env = new MockEnvironment();
        env.setProperty("app.jwt.secret", "a-random-secret-with-more-than-32-bytes-2026");
        env.setProperty("spring.datasource.password", "a-strong-db-password-2026");
        env.setProperty("app.channel.sms.mock.fixed-code", "123456");
        env.setProperty("app.channel.mock.endpoints-enabled", "true");

        ProductionConfigGuard.Result result = ProductionConfigGuard.validate(env);
        assertThat(result.errors()).anyMatch(e -> e.contains("MOCK_SMS_CODE"));
        assertThat(result.errors()).anyMatch(e -> e.contains("MOCK_ENDPOINTS_ENABLED"));
    }

    @Test
    void emptyProfileRejectsMockChannelAndPlaceholderSecrets() {
        MockEnvironment env = new MockEnvironment();
        env.setProperty("app.jwt.secret", "dev-only-secret-do-not-use-in-production-2026");
        env.setProperty("spring.datasource.password", "change-me-app");
        env.setProperty("app.channel.mode", "mock");
        env.setProperty("app.demo.enabled", "true");

        ProductionConfigGuard.Result result = ProductionConfigGuard.validate(env);
        assertThat(result.errors()).anyMatch(e -> e.contains("JWT_SECRET"));
        assertThat(result.errors()).anyMatch(e -> e.contains("DB_PASSWORD"));
        assertThat(result.errors()).anyMatch(e -> e.contains("CHANNEL_MODE=mock"));
        assertThat(result.errors()).anyMatch(e -> e.contains("DEMO_ENABLED"));
    }

    @Test
    void emptyChannelModeFailsOutsideDemoAndTest() {
        MockEnvironment env = new MockEnvironment();
        env.setProperty("app.jwt.secret", "a-random-secret-with-more-than-32-bytes-2026");
        env.setProperty("spring.datasource.password", "a-strong-db-password-2026");
        env.setProperty("app.privacy.id-hmac-secret", "Zm9vYmFyLWhmac-production-secret-2026-random-48bytes");

        ProductionConfigGuard.Result result = ProductionConfigGuard.validate(env);

        assertThat(result.errors()).anyMatch(e -> e.contains("CHANNEL_MODE"));
    }

    @Test
    void weakHmacSecretRejectedInProduction() {
        MockEnvironment env = baseProd();
        env.setProperty("app.privacy.id-hmac-secret", "short-secret");

        ProductionConfigGuard.Result result = ProductionConfigGuard.validate(env);

        assertThat(result.errors()).anyMatch(e -> e.contains("ID_HMAC_SECRET"));
    }

    private MockEnvironment baseProd() {
        MockEnvironment env = new MockEnvironment();
        env.setActiveProfiles("prod");
        env.setProperty("app.demo.enabled", "false");
        env.setProperty("app.channel.mock.endpoints-enabled", "false");
        env.setProperty("app.channel.mode", "production");
        env.setProperty("app.bootstrap-admin.enabled", "true");
        env.setProperty("app.bootstrap-admin.username", "ops-admin");
        env.setProperty("app.bootstrap-admin.password", "Strong-Admin-Pass-2026");
        env.setProperty("app.cors.allowed-origins", "https://books.example.com");
        return env;
    }
}
