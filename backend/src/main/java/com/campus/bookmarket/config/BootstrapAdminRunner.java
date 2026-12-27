package com.campus.bookmarket.config;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.campus.bookmarket.entity.User;
import com.campus.bookmarket.mapper.UserMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

/**
 * production 初始管理员引导：账号/密码/手机号全部来自环境变量，仓库不提供默认值。
 * 已存在同名账号时不会重置密码，只校验其角色。
 */
@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "app.bootstrap-admin.enabled", havingValue = "true")
public class BootstrapAdminRunner implements ApplicationRunner {

    private final UserMapper userMapper;
    private final PasswordEncoder passwordEncoder;
    private final org.springframework.core.env.Environment environment;

    @Override
    public void run(ApplicationArguments args) {
        String username = environment.getProperty("app.bootstrap-admin.username", "").trim();
        String password = environment.getProperty("app.bootstrap-admin.password", "");
        String phone = environment.getProperty("app.bootstrap-admin.phone", "").trim();
        if (!StringUtils.hasText(username) || !StringUtils.hasText(password)) {
            throw new IllegalStateException("BOOTSTRAP_ADMIN_USERNAME / BOOTSTRAP_ADMIN_PASSWORD 未配置");
        }
        User existing = userMapper.selectOne(new LambdaQueryWrapper<User>().eq(User::getUsername, username));
        if (existing != null) {
            if (!"ADMIN".equals(existing.getRole())) {
                throw new IllegalStateException("BOOTSTRAP_ADMIN_USERNAME 已被非管理员账号占用：" + username);
            }
            log.info("bootstrap_admin_exists username={}", username);
            return;
        }
        if (StringUtils.hasText(phone) && userMapper.selectCount(
                new LambdaQueryWrapper<User>().eq(User::getPhone, phone)) > 0) {
            throw new IllegalStateException("BOOTSTRAP_ADMIN_PHONE 已被其他账号使用");
        }
        User admin = new User();
        admin.setUsername(username);
        admin.setPassword(passwordEncoder.encode(password));
        admin.setNickname("平台管理员");
        admin.setPhone(StringUtils.hasText(phone) ? phone : null);
        admin.setRole("ADMIN");
        admin.setCreditScore(100);
        admin.setStatus(1);
        admin.setRealNameStatus("unverified");
        admin.setTokenVersion(0);
        admin.setDeleted(0);
        userMapper.insert(admin);
        log.info("bootstrap_admin_created username={}", username);
    }
}
