package com.campus.bookmarket.config;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeansException;
import org.springframework.beans.factory.config.BeanFactoryPostProcessor;
import org.springframework.beans.factory.config.ConfigurableListableBeanFactory;
import org.springframework.context.EnvironmentAware;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

/**
 * 启动时执行配置安全校验，production 缺配置直接 fail-fast。
 *
 * <p>使用 {@link BeanFactoryPostProcessor} 而不是普通 Bean，确保校验发生在 DataSource / Flyway
 * 初始化之前：即使数据库连不上，也能先拿到完整的缺失配置清单。</p>
 */
@Slf4j
@Component
public class StartupConfigValidator implements BeanFactoryPostProcessor, EnvironmentAware {

    private Environment environment;

    @Override
    public void setEnvironment(Environment environment) {
        this.environment = environment;
    }

    @Override
    public void postProcessBeanFactory(ConfigurableListableBeanFactory beanFactory) throws BeansException {
        ProductionConfigGuard.Result result = ProductionConfigGuard.validate(environment);
        result.warnings().forEach(w -> log.warn("config_warning {}", w));
        if (!result.ok()) {
            String message = "启动配置校验失败，请修复以下问题后重试：\n - "
                    + String.join("\n - ", result.errors())
                    + "\n配置说明见 docs/INTEGRATION.md 与 .env.example";
            log.error(message);
            throw new IllegalStateException(message);
        }
        log.info("config_validation_passed profiles={}", String.join(",",
                environment.getActiveProfiles()));
    }
}
