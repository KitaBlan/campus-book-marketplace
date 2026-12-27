package com.campus.bookmarket.config;

import com.campus.bookmarket.channel.identity.IdentityGateway;
import com.campus.bookmarket.channel.logistics.LogisticsGateway;
import com.campus.bookmarket.channel.moderation.ImageModerationGateway;
import com.campus.bookmarket.channel.payment.PaymentGateway;
import com.campus.bookmarket.channel.sms.SmsGateway;
import com.campus.bookmarket.channel.storage.ObjectStorage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.InitializingBean;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.List;

/**
 * production/strict 模式的 Bean 级校验：配置齐全但真实适配器没有实现时，
 * 在启动早期给出明确缺失清单，而不是等到运行期才发现能力不可用。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ProductionBeanGuard implements InitializingBean {

    private final Environment environment;
    private final ObjectProvider<SmsGateway> smsGateway;
    private final ObjectProvider<IdentityGateway> identityGateway;
    private final ObjectProvider<LogisticsGateway> logisticsGateway;
    private final ObjectProvider<ObjectStorage> objectStorage;
    private final ObjectProvider<ImageModerationGateway> imageModerationGateway;
    private final List<PaymentGateway> paymentGateways;

    @Override
    public void afterPropertiesSet() {
        boolean prod = environment.acceptsProfiles(Profiles.of("prod", "production"));
        boolean strict = prod || environment.getProperty("app.security.strict-config", Boolean.class, false);
        if (!strict) {
            return;
        }
        List<String> errors = new ArrayList<>();
        if (smsGateway.getIfAvailable() == null) {
            errors.add("缺少 SmsGateway 实现：请实现真实短信适配器（SMS_PROVIDER）或仅 demo/test 使用 Mock");
        }
        if (identityGateway.getIfAvailable() == null) {
            errors.add("缺少 IdentityGateway 实现：请实现真实实名适配器（REALNAME_PROVIDER）");
        }
        if (logisticsGateway.getIfAvailable() == null) {
            errors.add("缺少 LogisticsGateway 实现：请实现真实物流适配器（LOGISTICS_PROVIDER）");
        }
        if (objectStorage.getIfAvailable() == null) {
            errors.add("缺少 ObjectStorage 实现：请实现真实对象存储适配器（STORAGE_PROVIDER）");
        }
        if (imageModerationGateway.getIfAvailable() == null) {
            errors.add("缺少 ImageModerationGateway 实现：请接入真实图片审核服务（IMAGE_MODERATION_PROVIDER）");
        } else {
            String imageProvider = environment.getProperty("app.channel.moderation.provider", "");
            if (!StringUtils.hasText(imageProvider)) {
                errors.add("缺少 IMAGE_MODERATION_PROVIDER（app.channel.moderation.provider）："
                        + "production 必须显式配置图片审核服务");
            } else if (!imageProvider.equalsIgnoreCase(imageModerationGateway.getIfAvailable().provider())) {
                errors.add("图片审核渠道 " + imageProvider + " 没有对应的 ImageModerationGateway 实现");
            }
        }
        String provider = environment.getProperty("app.channel.payment.provider", "");
        if (paymentGateways.isEmpty()) {
            errors.add("缺少 PaymentGateway 实现：production 至少需要配置一个真实支付渠道");
        } else if (StringUtils.hasText(provider)
                && paymentGateways.stream().noneMatch(g -> provider.equalsIgnoreCase(g.channel()))) {
            errors.add("支付渠道 " + provider + " 没有对应的 PaymentGateway 实现");
        }
        if (!errors.isEmpty()) {
            String message = "生产适配器校验失败，请实现并注册以下 Bean 后重试：\n - "
                    + String.join("\n - ", errors);
            log.error(message);
            throw new IllegalStateException(message);
        }
        log.info("production_bean_validation_passed paymentGateways={}", paymentGateways.size());
    }
}
