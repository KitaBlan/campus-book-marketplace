package com.campus.bookmarket.util;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/** X-Forwarded-For 只信任可信代理链。 */
class IpUtilTest {

    @AfterEach
    void reset() {
        IpUtil.configure("127.0.0.1/32,::1/128");
    }

    @Test
    void untrustedDirectPeerCannotSpoofForwardedFor() {
        IpUtil.configure("10.0.0.0/8");
        assertThat(IpUtil.resolve("203.0.113.9", "1.2.3.4", null)).isEqualTo("203.0.113.9");
    }

    @Test
    void walksProxyChainFromRightToLeft() {
        IpUtil.configure("10.0.0.0/8");
        assertThat(IpUtil.resolve("10.0.0.5", "1.2.3.4, 10.0.0.6", null)).isEqualTo("1.2.3.4");
        assertThat(IpUtil.resolve("10.0.0.5", "8.8.8.8", null)).isEqualTo("8.8.8.8");
    }

    @Test
    void fallsBackToRealIpOnlyBehindTrustedProxy() {
        IpUtil.configure("10.0.0.0/8");
        assertThat(IpUtil.resolve("10.0.0.5", null, "9.9.9.9")).isEqualTo("9.9.9.9");
        assertThat(IpUtil.resolve("203.0.113.9", null, "9.9.9.9")).isEqualTo("203.0.113.9");
    }
}
