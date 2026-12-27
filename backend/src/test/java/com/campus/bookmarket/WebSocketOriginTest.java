package com.campus.bookmarket;

import com.campus.bookmarket.config.WebSocketConfig;
import org.junit.jupiter.api.Test;
import org.springframework.web.cors.CorsConfiguration;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** B4：WebSocket 握手来源复用 CORS 白名单，禁止通配符。 */
class WebSocketOriginTest {

    @Test
    void allowedOriginsComeFromCorsListAndUnknownOriginIsRejected() {
        List<String> patterns = WebSocketConfig.parseOrigins(
                "http://localhost:5173, http://127.0.0.1:8081 ,");
        assertThat(patterns).containsExactly("http://localhost:5173", "http://127.0.0.1:8081");

        CorsConfiguration config = new CorsConfiguration();
        config.setAllowedOriginPatterns(patterns);
        assertThat(config.checkOrigin("http://localhost:5173")).isEqualTo("http://localhost:5173");
        assertThat(config.checkOrigin("http://127.0.0.1:8081")).isEqualTo("http://127.0.0.1:8081");
        assertThat(config.checkOrigin("http://evil.example")).isNull();
    }

    @Test
    void wildcardAndBlankOriginsAreDropped() {
        assertThat(WebSocketConfig.parseOrigins("*")).isEmpty();
        assertThat(WebSocketConfig.parseOrigins("  ")).isEmpty();
        assertThat(WebSocketConfig.parseOrigins("https://books.example.com,*"))
                .containsExactly("https://books.example.com");
    }
}
