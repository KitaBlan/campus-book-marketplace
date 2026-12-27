package com.campus.bookmarket.channel.moderation;

import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.net.InetAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** HTTP 图片审核适配器：配置 fail-fast、SSRF 防护、DNS 重绑定防护与响应体限制。 */
class HttpImageModerationGatewayTest {

    private final ImageModerationGateway.ImageCommand command =
            new ImageModerationGateway.ImageCommand(1L, "a.png", "image/png", 4, new byte[]{1, 2, 3, 4});

    @Test
    void missingEndpointOrKeyFailsFast() {
        HttpImageModerationGateway gateway = new HttpImageModerationGateway();
        ReflectionTestUtils.setField(gateway, "endpoint", "");
        ReflectionTestUtils.setField(gateway, "apiKey", "");
        assertThatThrownBy(gateway::init).isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("IMAGE_MODERATION_ENDPOINT");
    }

    @Test
    void rejectsInsecureOrPrivateEndpoints() {
        assertThatThrownBy(() -> HttpImageModerationGateway.validateEndpoint("http://203.0.113.10/check"))
                .hasMessageContaining("https");
        assertThatThrownBy(() -> HttpImageModerationGateway.validateEndpoint("https://localhost/check"))
                .hasMessageContaining("内网");
        assertThatThrownBy(() -> HttpImageModerationGateway.validateEndpoint("https://127.0.0.1/check"))
                .hasMessageContaining("内网");
        assertThatThrownBy(() -> HttpImageModerationGateway.validateEndpoint("https://10.0.0.5/check"))
                .hasMessageContaining("内网");
        assertThatThrownBy(() -> HttpImageModerationGateway.validateEndpoint("https://192.168.1.9/check"))
                .hasMessageContaining("内网");
        assertThatThrownBy(() -> HttpImageModerationGateway.validateEndpoint("https://169.254.169.254/latest"))
                .hasMessageContaining("内网");
        assertThatThrownBy(() -> HttpImageModerationGateway.validateEndpoint("https://[::1]/check"))
                .hasMessageContaining("内网");
        assertThatThrownBy(() -> HttpImageModerationGateway.validateEndpoint("https://metadata.google.internal/"))
                .hasMessageContaining("内网");
    }

    @Test
    void pinsPublicAddressAtStartup() throws Exception {
        HttpImageModerationGateway gateway = gateway("https://203.0.113.10/check");

        assertThat((InetAddress) ReflectionTestUtils.getField(gateway, "pinnedAddress"))
                .isEqualTo(InetAddress.getByName("203.0.113.10"));
        assertThat(ReflectionTestUtils.getField(gateway, "pinnedHost"))
                .isEqualTo("203.0.113.10");
    }

    @Test
    void mapsResponseAndSendsBody() {
        HttpImageModerationGateway gateway = gateway("https://203.0.113.10/check");
        List<byte[]> sent = new CopyOnWriteArrayList<>();
        gateway.transport = (uri, address, body, timeoutMs, maxBytes) -> {
            sent.add(body);
            return new HttpImageModerationGateway.Response(200,
                    "{\"action\":\"REJECT\",\"labels\":[\"porn\"],\"reason\":\"违规\"}"
                            .getBytes(StandardCharsets.UTF_8));
        };

        ImageModerationGateway.Result result = gateway.check(command);

        assertThat(result.action()).isEqualTo(ImageModerationGateway.Action.REJECT);
        assertThat(result.labels()).containsExactly("porn");
        assertThat(new String(sent.get(0), StandardCharsets.UTF_8))
                .contains("\"filename\":\"a.png\"").contains("\"contentBase64\":\"AQIDBA==\"");
    }

    @Test
    void redirectResponsesAreNotFollowed() {
        HttpImageModerationGateway gateway = gateway("https://203.0.113.10/check");
        gateway.transport = (uri, address, body, timeoutMs, maxBytes) -> new HttpImageModerationGateway.Response(
                302, "https://evil.example.com/steal".getBytes(StandardCharsets.UTF_8));

        ImageModerationGateway.Result result = gateway.check(command);

        assertThat(result.action()).isEqualTo(ImageModerationGateway.Action.MANUAL_REVIEW);
    }

    @Test
    void oversizedResponseFallsBackToManualReview() {
        HttpImageModerationGateway gateway = gateway("https://203.0.113.10/check");
        ReflectionTestUtils.setField(gateway, "maxResponseBytes", 16L);
        gateway.transport = (uri, address, body, timeoutMs, maxBytes) -> new HttpImageModerationGateway.Response(
                200, ("{\"action\":\"APPROVE\",\"padding\":\"" + "x".repeat(100) + "\"}")
                        .getBytes(StandardCharsets.UTF_8));

        ImageModerationGateway.Result result = gateway.check(command);

        assertThat(result.action()).isEqualTo(ImageModerationGateway.Action.MANUAL_REVIEW);
        assertThat(result.reason()).contains("响应体过大");
    }

    /**
     * DNS 重绑定：第一次解析得到公网 IP（启动校验通过），随后域名被改成私网地址。
     * 适配器只解析一次并固定 IP，实际连接仍是第一次校验过的公网地址，第二次解析从未发生。
     */
    @Test
    void dnsRebindingAfterValidationCannotRedirectConnection() throws Exception {
        HttpImageModerationGateway gateway = new HttpImageModerationGateway();
        AtomicInteger resolutions = new AtomicInteger();
        InetAddress publicIp = InetAddress.getByName("203.0.113.10");
        InetAddress privateIp = InetAddress.getByName("127.0.0.1");
        gateway.resolver = host -> resolutions.incrementAndGet() == 1
                ? new InetAddress[]{publicIp} : new InetAddress[]{privateIp};
        configure(gateway, "https://moderation.example.com/check");
        gateway.init();
        List<InetAddress> connected = new CopyOnWriteArrayList<>();
        gateway.transport = (uri, address, body, timeoutMs, maxBytes) -> {
            connected.add(address);
            return new HttpImageModerationGateway.Response(200,
                    "{\"action\":\"APPROVE\"}".getBytes(StandardCharsets.UTF_8));
        };

        ImageModerationGateway.Result result = gateway.check(command);

        assertThat(result.action()).isEqualTo(ImageModerationGateway.Action.APPROVE);
        assertThat(resolutions).hasValue(1);
        assertThat(connected).containsExactly(publicIp);
        assertThat(connected).doesNotContain(privateIp);
    }

    @Test
    void privateAddressAtStartupFailsFast() throws Exception {
        HttpImageModerationGateway gateway = new HttpImageModerationGateway();
        InetAddress privateIp = InetAddress.getByName("10.0.0.5");
        gateway.resolver = host -> new InetAddress[]{privateIp};
        configure(gateway, "https://moderation.example.com/check");

        assertThatThrownBy(gateway::init).isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("内网");
    }

    private HttpImageModerationGateway gateway(String endpoint) {
        HttpImageModerationGateway gateway = new HttpImageModerationGateway();
        configure(gateway, endpoint);
        gateway.init();
        return gateway;
    }

    private void configure(HttpImageModerationGateway gateway, String endpoint) {
        ReflectionTestUtils.setField(gateway, "endpoint", endpoint);
        ReflectionTestUtils.setField(gateway, "apiKey", "test-key");
        ReflectionTestUtils.setField(gateway, "timeoutMs", 2000L);
        ReflectionTestUtils.setField(gateway, "maxResponseBytes", 65536L);
    }
}
