package com.campus.bookmarket.config;

import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * 启动配置安全校验。纯函数实现，便于单元测试。
 *
 * <p>规则：
 * <ul>
 *   <li>JWT_SECRET / DB 密码为空：任何 profile 都直接失败；</li>
 *   <li>production：禁止 demo 数据、默认管理员、mock 渠道与 mock 端点，真实渠道参数缺失时
 *       汇总后一次性报错；</li>
 *   <li>demo/test：允许 demo 默认值，只输出警告。</li>
 * </ul></p>
 */
public final class ProductionConfigGuard {

    private static final Set<String> DEFAULT_DB_PASSWORDS = Set.of(
            "bookmarket", "bookmarket@2026", "bookmarket@app2026", "change-me", "change-me-app",
            "root", "password", "123456", "apppass@2026");
    private static final Set<String> DEFAULT_JWT_SECRETS = Set.of(
            "dev-only-secret-do-not-use-in-production-2026",
            "demo-only-jwt-secret-do-not-use-in-production-2026-32bytes");
    private static final Set<String> DEFAULT_MOCK_SECRETS = Set.of(
            "mock-pay-secret-change-me", "mock-logistics-secret-change-me",
            "demo-mock-pay-secret", "demo-mock-logistics-secret", "change-me-mock-pay",
            "change-me-mock-logistics");

    public record Result(List<String> errors, List<String> warnings) {
        public boolean ok() {
            return errors.isEmpty();
        }
    }

    private ProductionConfigGuard() {
    }

    public static Result validate(Environment env) {
        List<String> errors = new ArrayList<>();
        List<String> warnings = new ArrayList<>();
        boolean test = env.acceptsProfiles(Profiles.of("test"));
        boolean prod = env.acceptsProfiles(Profiles.of("prod", "production"));
        boolean demo = env.acceptsProfiles(Profiles.of("demo"));
        // 空 profile（默认 compose 启动）同样按严格标准校验：不允许 mock 渠道、占位口令静默启动。
        boolean emptyProfile = !prod && !demo && !test;
        boolean strict = prod || emptyProfile
                || env.getProperty("app.security.strict-config", Boolean.class, false);

        String jwt = env.getProperty("app.jwt.secret", "");
        if (!StringUtils.hasText(jwt)) {
            errors.add("JWT_SECRET（app.jwt.secret）为空，至少需要 32 字节随机串");
        } else if (jwt.length() < 32) {
            errors.add("JWT_SECRET 长度不足 32 字符");
        } else if (strict && (DEFAULT_JWT_SECRETS.contains(jwt) || jwt.toLowerCase(Locale.ROOT).contains("change-me"))) {
            errors.add("JWT_SECRET 仍是示例/默认值，production 必须使用独立随机密钥");
        }

        String dbPassword = env.getProperty("spring.datasource.password", "");
        if (!StringUtils.hasText(dbPassword)) {
            errors.add("APP_DB_PASSWORD（spring.datasource.password）为空");
        } else if (strict && isDefaultDbPassword(dbPassword)) {
            errors.add("APP_DB_PASSWORD 仍是默认或占位密码，production 必须更换");
        }

        String idHmac = env.getProperty("app.privacy.id-hmac-secret", "");
        if (strict && !StringUtils.hasText(idHmac)) {
            errors.add("ID_HMAC_SECRET（app.privacy.id-hmac-secret）为空，无法安全存储身份证号");
        } else if (StringUtils.hasText(idHmac)) {
            if (strict && idHmac.length() < 32) {
                errors.add("ID_HMAC_SECRET 长度不足 32 字符，请使用 openssl rand -base64 32 生成");
            } else if (strict && distinctChars(idHmac) < 12) {
                errors.add("ID_HMAC_SECRET 熵过低（重复字符过多），请使用 openssl rand -base64 32 生成");
            } else if (isDefaultDbPassword(idHmac) || idHmac.toLowerCase(Locale.ROOT).contains("change-me")) {
                warnings.add("ID_HMAC_SECRET 看起来是常见弱值，建议使用 openssl rand -base64 32");
            }
        }

        String mode = env.getProperty("app.channel.mode", "");
        if (!StringUtils.hasText(mode)) {
            if (!demo && !test) {
                // 空 profile / production 必须显式配置渠道模式，避免无适配器静默启动。
                errors.add("CHANNEL_MODE（app.channel.mode）为空，必须显式配置为 mock（仅 demo/test）或 production");
            } else {
                warnings.add("CHANNEL_MODE 未配置，非 production 环境将无法创建渠道适配器");
            }
        }

        if (prod) {
            if (demo) {
                errors.add("production 与 demo profile 不能同时启用");
            }
            if (env.getProperty("app.demo.enabled", Boolean.class, false)) {
                errors.add("production 禁止 app.demo.enabled=true");
            }
            String locations = env.getProperty("spring.flyway.locations", "");
            if (locations.contains("db/seed")) {
                errors.add("production 禁止加载 demo seed（spring.flyway.locations 含 db/seed）");
            }
            if ("mock".equalsIgnoreCase(mode)) {
                errors.add("production 禁止 CHANNEL_MODE=mock，必须配置真实支付/短信/实名/物流/存储渠道");
            }
            if (env.getProperty("app.channel.mock.endpoints-enabled", Boolean.class, false)) {
                errors.add("production 禁止开启 mock 回调/收银台端点");
            }
            validateMockSafety(env, errors);
            validateChannelConfig(env, errors);
            validateBootstrapAdmin(env, errors);
            validateCors(env, errors, warnings);
        } else if (!test) {
            // 固定验证码 / Mock 端点只允许 demo/test，避免默认部署被 123456 绕过。
            String fixedCode = env.getProperty("app.channel.sms.mock.fixed-code", "");
            if (StringUtils.hasText(fixedCode) && !demo) {
                errors.add("MOCK_SMS_CODE（app.channel.sms.mock.fixed-code）只允许在 demo/test 生效");
            }
            if (env.getProperty("app.channel.mock.endpoints-enabled", Boolean.class, false) && !demo) {
                errors.add("MOCK_ENDPOINTS_ENABLED=true 只允许在 demo/test 生效");
            }
            if (!demo) {
                if ("mock".equalsIgnoreCase(mode)) {
                    errors.add("默认/生产 profile 禁止 CHANNEL_MODE=mock；本地演示请显式设置 SPRING_PROFILES_ACTIVE=demo");
                }
                if (env.getProperty("app.demo.enabled", Boolean.class, false)) {
                    errors.add("DEMO_ENABLED=true 只允许在 demo/test 生效");
                }
            }
            if (StringUtils.hasText(mode) && !"mock".equalsIgnoreCase(mode)) {
                warnings.add("非 production 环境使用 CHANNEL_MODE=" + mode + "，请确认已注册对应适配器");
            }
            if (DEFAULT_JWT_SECRETS.contains(jwt)) {
                warnings.add("正在使用 demo 默认 JWT_SECRET，仅限 demo/test");
            }
            if (isDefaultDbPassword(dbPassword)) {
                warnings.add("正在使用 demo 默认 APP_DB_PASSWORD，仅限 demo/test");
            }
            if (DEFAULT_MOCK_SECRETS.contains(env.getProperty("app.channel.payment.mock.secret", ""))
                    || DEFAULT_MOCK_SECRETS.contains(env.getProperty("app.channel.logistics.mock.secret", ""))) {
                warnings.add("正在使用 demo 默认 Mock 渠道密钥，仅限 demo/test");
            }
        }
        return new Result(errors, warnings);
    }

    /** production 额外校验 Mock 固定验证码/默认密钥，避免误注入。 */
    private static void validateMockSafety(Environment env, List<String> errors) {
        String fixedCode = env.getProperty("app.channel.sms.mock.fixed-code", "");
        if (StringUtils.hasText(fixedCode)) {
            errors.add("production 禁止注入 MOCK_SMS_CODE（app.channel.sms.mock.fixed-code），固定验证码仅限 demo/test");
        }
        String paySecret = env.getProperty("app.channel.payment.mock.secret", "");
        if (DEFAULT_MOCK_SECRETS.contains(paySecret)) {
            errors.add("production 禁止使用默认 Mock 支付密钥（MOCK_PAY_SECRET）");
        }
        String logisticsSecret = env.getProperty("app.channel.logistics.mock.secret", "");
        if (DEFAULT_MOCK_SECRETS.contains(logisticsSecret)) {
            errors.add("production 禁止使用默认 Mock 物流密钥（MOCK_LOGISTICS_SECRET）");
        }
    }

    private static boolean isDefaultDbPassword(String value) {
        return DEFAULT_DB_PASSWORDS.contains(value.toLowerCase(Locale.ROOT));
    }

    private static void validateChannelConfig(Environment env, List<String> errors) {
        String defaultChannel = env.getProperty("app.payment.default-channel", "");
        if (!StringUtils.hasText(defaultChannel) || "mock".equalsIgnoreCase(defaultChannel)) {
            errors.add("PAYMENT_CHANNEL（app.payment.default-channel）生产必须配置为真实渠道，不能为空或 mock");
        }
        String paymentProvider = env.getProperty("app.channel.payment.provider", "");
        if (!StringUtils.hasText(paymentProvider)) {
            errors.add("缺少 PAYMENT_PROVIDER：production 需明确 wechat 或 alipay");
        } else if ("wechat".equalsIgnoreCase(paymentProvider)) {
            require(env, errors, "WECHAT_PAY_APP_ID", "app.channel.wechat.pay.app-id");
            require(env, errors, "WECHAT_PAY_MCH_ID", "app.channel.wechat.pay.mch-id");
            require(env, errors, "WECHAT_PAY_API_V3_KEY", "app.channel.wechat.pay.api-v3-key");
            require(env, errors, "WECHAT_PAY_MERCHANT_SERIAL_NO", "app.channel.wechat.pay.merchant-serial-no");
            require(env, errors, "WECHAT_PAY_PRIVATE_KEY_PATH", "app.channel.wechat.pay.private-key-path");
        } else if ("alipay".equalsIgnoreCase(paymentProvider)) {
            require(env, errors, "ALIPAY_APP_ID", "app.channel.alipay.app-id");
            require(env, errors, "ALIPAY_PRIVATE_KEY", "app.channel.alipay.private-key");
            require(env, errors, "ALIPAY_PUBLIC_KEY", "app.channel.alipay.public-key");
        } else {
            errors.add("PAYMENT_PROVIDER 不支持：" + paymentProvider + "（可选 wechat/alipay）");
        }

        require(env, errors, "SMS_PROVIDER", "app.channel.sms.provider");
        require(env, errors, "SMS_ACCESS_KEY_ID", "app.channel.sms.access-key-id");
        require(env, errors, "SMS_ACCESS_KEY_SECRET", "app.channel.sms.access-key-secret");
        require(env, errors, "SMS_SIGN_NAME", "app.channel.sms.sign-name");
        require(env, errors, "SMS_TEMPLATE_CODE", "app.channel.sms.template-code");

        require(env, errors, "REALNAME_PROVIDER", "app.channel.realname.provider");
        require(env, errors, "REALNAME_ACCESS_KEY_ID", "app.channel.realname.access-key-id");
        require(env, errors, "REALNAME_ACCESS_KEY_SECRET", "app.channel.realname.access-key-secret");

        require(env, errors, "LOGISTICS_PROVIDER", "app.channel.logistics.provider");
        require(env, errors, "KUAIDI100_CUSTOMER", "app.channel.kuaidi100.customer");
        require(env, errors, "KUAIDI100_KEY", "app.channel.kuaidi100.key");

        String storageProvider = env.getProperty("app.channel.storage.provider", "");
        if (!StringUtils.hasText(storageProvider) || "local".equalsIgnoreCase(storageProvider)) {
            errors.add("STORAGE_PROVIDER 必须配置为真实对象存储（如 oss），production 不允许本地磁盘");
        } else {
            require(env, errors, "ALIYUN_OSS_ENDPOINT", "app.channel.aliyun.oss.endpoint");
            require(env, errors, "ALIYUN_OSS_BUCKET", "app.channel.aliyun.oss.bucket");
            require(env, errors, "ALIYUN_OSS_ACCESS_KEY_ID", "app.channel.aliyun.oss.access-key-id");
            require(env, errors, "ALIYUN_OSS_ACCESS_KEY_SECRET", "app.channel.aliyun.oss.access-key-secret");
        }

        String imageProvider = env.getProperty("app.channel.moderation.provider", "");
        if (!StringUtils.hasText(imageProvider)) {
            errors.add("缺少 IMAGE_MODERATION_PROVIDER：production 必须接入图片审核服务");
        } else if ("mock".equalsIgnoreCase(imageProvider)) {
            errors.add("production 禁止 IMAGE_MODERATION_PROVIDER=mock");
        } else if ("http".equalsIgnoreCase(imageProvider)) {
            require(env, errors, "IMAGE_MODERATION_ENDPOINT", "app.channel.moderation.http.endpoint");
            require(env, errors, "IMAGE_MODERATION_API_KEY", "app.channel.moderation.http.api-key");
        }
    }

    private static long distinctChars(String value) {
        return value.chars().distinct().count();
    }

    private static void validateBootstrapAdmin(Environment env, List<String> errors) {
        if (!env.getProperty("app.bootstrap-admin.enabled", Boolean.class, false)) {
            errors.add("production 必须设置 BOOTSTRAP_ADMIN_ENABLED=true 并提供初始管理员");
            return;
        }
        String username = env.getProperty("app.bootstrap-admin.username", "");
        String password = env.getProperty("app.bootstrap-admin.password", "");
        if (!StringUtils.hasText(username)) {
            errors.add("缺少 BOOTSTRAP_ADMIN_USERNAME");
        }
        if (!StringUtils.hasText(password)) {
            errors.add("缺少 BOOTSTRAP_ADMIN_PASSWORD");
        } else if (password.length() < 12 || isDefaultDbPassword(password)
                || password.toLowerCase(Locale.ROOT).contains("admin@123")) {
            errors.add("BOOTSTRAP_ADMIN_PASSWORD 过弱或仍是默认值，至少 12 位且不得使用示例密码");
        }
        String phone = env.getProperty("app.bootstrap-admin.phone", "");
        if (StringUtils.hasText(phone) && !phone.matches("^1[3-9]\\d{9}$")) {
            errors.add("BOOTSTRAP_ADMIN_PHONE 格式不正确");
        }
    }

    private static void validateCors(Environment env, List<String> errors, List<String> warnings) {
        String origins = env.getProperty("app.cors.allowed-origins", "");
        if (!StringUtils.hasText(origins)) {
            errors.add("CORS_ALLOWED_ORIGINS 为空，production 必须显式配置前端域名");
            return;
        }
        if (origins.contains("*")) {
            errors.add("production CORS 禁止通配符 *，请配置精确域名");
        }
        if (origins.contains("localhost") || origins.contains("127.0.0.1")) {
            warnings.add("production CORS 仍包含 localhost/127.0.0.1，请确认是否为调试用途");
        }
    }

    private static void require(Environment env, List<String> errors, String envName, String property) {
        if (!StringUtils.hasText(env.getProperty(property, ""))) {
            errors.add("缺少 " + envName + "（" + property + "）");
        }
    }
}
