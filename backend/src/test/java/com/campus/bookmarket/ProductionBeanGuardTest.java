package com.campus.bookmarket;

import com.campus.bookmarket.channel.identity.IdentityGateway;
import com.campus.bookmarket.channel.logistics.LogisticsGateway;
import com.campus.bookmarket.channel.moderation.ImageModerationGateway;
import com.campus.bookmarket.channel.payment.PaymentGateway;
import com.campus.bookmarket.channel.sms.SmsGateway;
import com.campus.bookmarket.channel.storage.ObjectStorage;
import com.campus.bookmarket.config.ProductionBeanGuard;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

/** P0 阶段一：production 只有配置、没有真实适配器 Bean 时必须启动失败。 */
class ProductionBeanGuardTest {

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withBean(ProductionBeanGuard.class)
            .withPropertyValues("app.security.strict-config=true");

    @Test
    void failsWhenProductionAdaptersAreMissing() {
        runner.run(context -> {
            assertThat(context).hasFailed();
            assertThat(context.getStartupFailure()).hasStackTraceContaining("缺少 SmsGateway");
            assertThat(context.getStartupFailure()).hasStackTraceContaining("缺少 ObjectStorage");
            assertThat(context.getStartupFailure()).hasStackTraceContaining("缺少 ImageModerationGateway");
            assertThat(context.getStartupFailure()).hasStackTraceContaining("缺少 PaymentGateway");
        });
    }

    @Test
    void passesWhenAllAdaptersArePresent() {
        ImageModerationGateway imageGateway = mock(ImageModerationGateway.class);
        org.mockito.Mockito.when(imageGateway.provider()).thenReturn("test");
        runner.withPropertyValues("app.channel.moderation.provider=test")
                .withBean(SmsGateway.class, () -> mock(SmsGateway.class))
                .withBean(IdentityGateway.class, () -> mock(IdentityGateway.class))
                .withBean(LogisticsGateway.class, () -> mock(LogisticsGateway.class))
                .withBean(ObjectStorage.class, () -> mock(ObjectStorage.class))
                .withBean(ImageModerationGateway.class, () -> imageGateway)
                .withBean(PaymentGateway.class, () -> mock(PaymentGateway.class))
                .run(context -> assertThat(context).hasNotFailed());
    }
}
