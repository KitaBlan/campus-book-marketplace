package com.campus.bookmarket.channel.identity;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.util.UUID;

/**
 * Mock 实名渠道：姓名为“测试拒绝”或证件号以 0000 结尾时返回不通过，其余合法输入直接通过，
 * 用于演示成功与失败两条分支。若配置 MOCK_REALNAME_ACCEPT_PREFIX（默认“测试”），
 * 姓名以该前缀开头时直接通过，便于演示环境构造可预期结果。
 * 注意：Mock 不校验真实身份，任何环境都不应据此授予高风险权限。
 */
@Slf4j
@Component
@ConditionalOnProperty(name = "app.channel.mode", havingValue = "mock", matchIfMissing = true)
public class MockIdentityGateway implements IdentityGateway {

    @Value("${app.channel.realname.mock.accept-prefix:}")
    private String acceptPrefix;

    @Override
    public String provider() {
        return "mock";
    }

    @Override
    public VerifyResult verify(VerifyCommand command) {
        boolean acceptedByPrefix = acceptPrefix != null && !acceptPrefix.isBlank()
                && command.realName() != null && command.realName().startsWith(acceptPrefix);
        boolean rejected = !acceptedByPrefix
                && (command.realName() != null && command.realName().contains("拒绝")
                || command.idNo() != null && command.idNo().endsWith("0000"));
        String ref = "MOCKID-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        log.info("mock_identity_verified userId={} name={} result={} ref={}",
                command.userId(), maskName(command.realName()), rejected ? "REJECTED" : "PASSED", ref);
        return new VerifyResult(!rejected, ref, rejected ? "mock 渠道判定身份信息不一致" : "mock 渠道认证通过");
    }

    private String maskName(String name) {
        if (name == null || name.isEmpty()) {
            return "";
        }
        return name.charAt(0) + "*".repeat(Math.max(1, name.length() - 1));
    }
}
