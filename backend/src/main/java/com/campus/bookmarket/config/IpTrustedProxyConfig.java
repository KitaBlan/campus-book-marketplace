package com.campus.bookmarket.config;

import com.campus.bookmarket.util.IpUtil;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;

@Configuration
@RequiredArgsConstructor
public class IpTrustedProxyConfig {

    @Value("${app.security.trusted-proxies:127.0.0.1/32,::1/128}")
    private String trustedProxies;

    @PostConstruct
    public void init() {
        IpUtil.configure(trustedProxies);
    }
}
