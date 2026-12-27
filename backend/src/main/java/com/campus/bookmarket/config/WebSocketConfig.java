package com.campus.bookmarket.config;

import com.campus.bookmarket.websocket.ChatWebSocketHandler;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.util.StringUtils;
import org.springframework.web.socket.config.annotation.EnableWebSocket;
import org.springframework.web.socket.config.annotation.WebSocketConfigurer;
import org.springframework.web.socket.config.annotation.WebSocketHandlerRegistration;
import org.springframework.web.socket.config.annotation.WebSocketHandlerRegistry;

import java.util.Arrays;
import java.util.List;

/**
 * WebSocket 握手来源校验：复用 HTTP 的 CORS_ALLOWED_ORIGINS 白名单，禁止通配符。
 */
@Configuration
@EnableWebSocket
@RequiredArgsConstructor
public class WebSocketConfig implements WebSocketConfigurer {

    private final ChatWebSocketHandler chatWebSocketHandler;
    private final IpHandshakeInterceptor ipHandshakeInterceptor;

    @Value("${app.cors.allowed-origins:}")
    private String allowedOrigins;

    @Override
    public void registerWebSocketHandlers(WebSocketHandlerRegistry registry) {
        WebSocketHandlerRegistration registration = registry.addHandler(chatWebSocketHandler, "/ws/chat")
                .addInterceptors(ipHandshakeInterceptor);
        List<String> origins = parseOrigins(allowedOrigins);
        if (origins.isEmpty()) {
            // 未配置白名单时拒绝所有跨域握手，避免默认放开 *。
            registration.setAllowedOrigins();
        } else {
            registration.setAllowedOriginPatterns(origins.toArray(String[]::new));
        }
    }

    /** 解析逗号分隔来源，过滤空值与通配符（* 会让任何站点都能携带用户令牌连接）。 */
    public static List<String> parseOrigins(String raw) {
        if (!StringUtils.hasText(raw)) {
            return List.of();
        }
        return Arrays.stream(raw.split(","))
                .map(String::trim)
                .filter(StringUtils::hasText)
                .filter(origin -> !"*".equals(origin))
                .toList();
    }
}
