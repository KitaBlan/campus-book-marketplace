package com.campus.bookmarket.websocket;

import com.campus.bookmarket.entity.Message;
import com.campus.bookmarket.entity.User;
import com.campus.bookmarket.mapper.UserMapper;
import com.campus.bookmarket.security.JwtUtil;
import com.campus.bookmarket.service.ChatService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.TextWebSocketHandler;

import java.io.IOException;
import java.time.LocalDateTime;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.concurrent.*;

@Slf4j
@Component
@RequiredArgsConstructor
public class ChatWebSocketHandler extends TextWebSocketHandler {

    private final JwtUtil jwtUtil;
    private final UserMapper userMapper;
    private final ChatService chatService;

    private final ObjectMapper mapper = new ObjectMapper();

    /** userId -> session */
    private final Map<Long, WebSocketSession> sessions = new ConcurrentHashMap<>();
    /** ip -> 连接数 */
    private final Map<String, Integer> ipConnections = new ConcurrentHashMap<>();
    /** userId -> 发送时间队列（限流） */
    private final Map<Long, Deque<Long>> rateBuckets = new ConcurrentHashMap<>();
    /**
     * userId -> 身份快照（tokenVersion/status）短 TTL 缓存。
     * 其他实例改密/封禁/注销后，本实例最迟在 TTL 内感知，避免每条消息都查库。
     */
    private final Map<Long, IdentitySnapshot> identityCache = new ConcurrentHashMap<>();

    private final ScheduledExecutorService scheduler = Executors.newSingleThreadScheduledExecutor(r -> {
        Thread t = new Thread(r, "ws-auth-timeout");
        t.setDaemon(true);
        return t;
    });

    @Value("${app.security.chat-rate-per-minute:30}")
    private int ratePerMinute;

    @Value("${app.security.chat-max-connections-per-ip:5}")
    private int maxConnectionsPerIp;

    /** 已认证连接的身份复检间隔：改密/注销/封禁后最迟在该时间内断开。 */
    @Value("${app.security.ws-revalidate-seconds:60}")
    private long revalidateSeconds;

    /** 过期会话主动扫描间隔（秒）。 */
    @Value("${app.security.ws-sweep-seconds:30}")
    private long sweepSeconds;

    /** 空闲超时（秒）：长时间无任何消息（含 ping）的连接主动关闭，0 表示不启用。 */
    @Value("${app.security.ws-idle-timeout-seconds:1800}")
    private long idleTimeoutSeconds;

    /** 跨实例身份缓存 TTL（秒）。 */
    @Value("${app.security.ws-user-cache-seconds:5}")
    private long userCacheSeconds;

    /** 每条会话的身份快照。 */
    private record IdentitySnapshot(Integer tokenVersion, Integer status, long fetchedAt) {
    }

    @PostConstruct
    void startSessionSweeper() {
        long period = Math.max(5, sweepSeconds);
        scheduler.scheduleWithFixedDelay(this::sweepSessions, period, period, TimeUnit.SECONDS);
        log.info("ws_session_sweeper_started periodSeconds={} idleTimeoutSeconds={}", period, idleTimeoutSeconds);
    }

    @Override
    public void afterConnectionEstablished(WebSocketSession session) {
        String ip = clientIp(session);
        int count = ipConnections.merge(ip, 1, Integer::sum);
        if (count > maxConnectionsPerIp) {
            send(session, error("同一 IP 连接数超过限制"));
            close(session, CloseStatus.POLICY_VIOLATION);
            ipConnections.merge(ip, -1, Integer::sum);
            return;
        }
        session.getAttributes().put("ip", ip);
        session.getAttributes().put("connectedAt", System.currentTimeMillis());
        session.getAttributes().put("lastActiveAt", System.currentTimeMillis());
        // 15 秒内未认证自动断开
        scheduler.schedule(() -> {
            if (session.isOpen() && session.getAttributes().get("userId") == null) {
                send(session, error("认证超时，连接已关闭"));
                close(session, CloseStatus.POLICY_VIOLATION);
            }
        }, 15, TimeUnit.SECONDS);
    }

    @Override
    protected void handleTextMessage(WebSocketSession session, TextMessage text) {
        session.getAttributes().put("lastActiveAt", System.currentTimeMillis());
        JsonNode node;
        try {
            node = mapper.readTree(text.getPayload());
        } catch (Exception e) {
            send(session, error("消息格式错误"));
            return;
        }
        if (session.getAttributes().get("userId") == null) {
            handleAuth(session, node);
            return;
        }
        Long userId = (Long) session.getAttributes().get("userId");
        if (!sessionValid(session, userId)) {
            return;
        }
        String type = node.path("type").asText("chat");
        if ("ping".equals(type)) {
            ObjectNode pong = mapper.createObjectNode();
            pong.put("type", "pong");
            send(session, pong);
            return;
        }
        if (!"chat".equals(type)) {
            send(session, error("不支持的消息类型"));
            return;
        }
        if (!allowSend(userId)) {
            send(session, error("发送过于频繁，请稍后再试（每分钟最多" + ratePerMinute + "条）"));
            return;
        }
        long toId = node.path("toId").asLong(0);
        String content = node.path("content").asText("");
        try {
            Message message = chatService.save(userId, toId, content);
            ObjectNode payload = mapper.createObjectNode();
            payload.put("type", "chat");
            payload.put("id", message.getId());
            payload.put("fromId", message.getFromId());
            payload.put("toId", message.getToId());
            payload.put("content", message.getContent());
            payload.put("createdAt", message.getCreatedAt() == null
                    ? LocalDateTime.now().toString() : message.getCreatedAt().toString());
            // 推送前复查接收方会话：已过期/被改密/被封禁时不推送并关闭连接。
            sendToUser(toId, payload);
            ObjectNode ack = mapper.createObjectNode();
            ack.put("type", "sent");
            ack.put("id", message.getId());
            ack.put("createdAt", message.getCreatedAt() == null
                    ? LocalDateTime.now().toString() : message.getCreatedAt().toString());
            send(session, ack);
        } catch (Exception e) {
            send(session, error(e.getMessage() == null ? "消息发送失败" : e.getMessage()));
        }
    }

    private void handleAuth(WebSocketSession session, JsonNode node) {
        if (!"auth".equals(node.path("type").asText())) {
            send(session, error("请先发送认证消息"));
            return;
        }
        String token = node.path("token").asText("");
        try {
            var claims = jwtUtil.parse(token);
            Long userId = claims.get("userId", Long.class);
            Integer version = claims.get("tokenVersion", Integer.class);
            User user = userMapper.selectById(userId);
            if (user == null || user.getStatus() != 1 || !user.getTokenVersion().equals(version)) {
                send(session, error("认证失败"));
                close(session, CloseStatus.POLICY_VIOLATION);
                return;
            }
            WebSocketSession old = sessions.put(userId, session);
            if (old != null && old.isOpen() && !old.getId().equals(session.getId())) {
                close(old, CloseStatus.NORMAL);
            }
            session.getAttributes().put("userId", userId);
            session.getAttributes().put("tokenVersion", version);
            session.getAttributes().put("tokenExpireAt",
                    claims.getExpiration() == null ? 0L : claims.getExpiration().getTime());
            session.getAttributes().put("lastAuthCheck", System.currentTimeMillis());
            session.getAttributes().put("lastActiveAt", System.currentTimeMillis());
            identityCache.put(userId, new IdentitySnapshot(user.getTokenVersion(), user.getStatus(),
                    System.currentTimeMillis()));
            ObjectNode ok = mapper.createObjectNode();
            ok.put("type", "auth_ok");
            ok.put("userId", userId);
            send(session, ok);
        } catch (Exception e) {
            send(session, error("认证失败：令牌无效或已过期"));
            close(session, CloseStatus.POLICY_VIOLATION);
        }
    }

    /**
     * 会话身份校验：JWT 过期/空闲超时立即断开；tokenVersion/账号状态按间隔复查，
     * 覆盖改密、注销、封禁等场景（跨实例改动依赖短 TTL 缓存 + 定时扫描兜底）。
     */
    private boolean sessionValid(WebSocketSession session, Long userId) {
        long now = System.currentTimeMillis();
        Object expireAt = session.getAttributes().get("tokenExpireAt");
        if (expireAt instanceof Long exp && exp > 0 && exp <= now) {
            invalidate(session, userId, "token_expired");
            return false;
        }
        if (idleTimeoutSeconds > 0) {
            Object activeAt = session.getAttributes().get("lastActiveAt");
            long lastActive = activeAt instanceof Long value ? value : now;
            if (now - lastActive > idleTimeoutSeconds * 1000L) {
                invalidate(session, userId, "idle_timeout");
                return false;
            }
        }
        Object last = session.getAttributes().get("lastAuthCheck");
        if (last instanceof Long checkedAt && now - checkedAt < revalidateSeconds * 1000L) {
            return true;
        }
        IdentitySnapshot identity = identityOf(userId);
        Object version = session.getAttributes().get("tokenVersion");
        if (userId == null || identity.tokenVersion() == null || identity.status() == null
                || identity.status() != 1 || !identity.tokenVersion().equals(version)) {
            invalidate(session, userId, "token_revoked");
            return false;
        }
        session.getAttributes().put("lastAuthCheck", now);
        return true;
    }

    /** 读取身份快照；短 TTL 内复用，兼顾跨实例感知与数据库压力。 */
    private IdentitySnapshot identityOf(Long userId) {
        long now = System.currentTimeMillis();
        IdentitySnapshot cached = userId == null ? null : identityCache.get(userId);
        if (cached != null && now - cached.fetchedAt() < userCacheSeconds * 1000L) {
            return cached;
        }
        User user = userId == null ? null : userMapper.selectById(userId);
        IdentitySnapshot fresh = new IdentitySnapshot(
                user == null ? null : user.getTokenVersion(),
                user == null ? -1 : user.getStatus(),
                now);
        if (userId != null) {
            identityCache.put(userId, fresh);
        }
        return fresh;
    }

    /** 定时扫描：主动关闭已过期/空闲超时/身份失效的连接，避免只能等客户端发消息才断开。 */
    void sweepSessions() {
        for (Map.Entry<Long, WebSocketSession> entry : sessions.entrySet()) {
            WebSocketSession session = entry.getValue();
            if (session == null || !session.isOpen()) {
                sessions.remove(entry.getKey(), session);
                continue;
            }
            try {
                sessionValid(session, entry.getKey());
            } catch (Exception e) {
                log.warn("ws_session_sweep_failed userId={} error={}", entry.getKey(), e.getMessage());
            }
        }
        long now = System.currentTimeMillis();
        identityCache.entrySet().removeIf(e -> now - e.getValue().fetchedAt() > 600_000L);
    }

    private void invalidate(WebSocketSession session, Long userId, String reason) {
        if (userId != null) {
            sessions.remove(userId, session);
            rateBuckets.remove(userId);
        }
        log.info("ws_session_invalidated userId={} reason={}", userId, reason);
        send(session, error("登录状态已失效，请重新登录"));
        close(session, CloseStatus.POLICY_VIOLATION);
    }

    private boolean allowSend(Long userId) {
        long now = System.currentTimeMillis();
        Deque<Long> bucket = rateBuckets.computeIfAbsent(userId, k -> new ArrayDeque<>());
        synchronized (bucket) {
            while (!bucket.isEmpty() && now - bucket.peekFirst() > 60_000) {
                bucket.pollFirst();
            }
            if (bucket.size() >= ratePerMinute) {
                return false;
            }
            bucket.addLast(now);
            return true;
        }
    }

    @Override
    public void afterConnectionClosed(WebSocketSession session, CloseStatus status) {
        Long userId = (Long) session.getAttributes().get("userId");
        if (userId != null) {
            // 精确匹配，避免新连接被旧连接的关闭事件误删
            sessions.remove(userId, session);
        }
        String ip = (String) session.getAttributes().get("ip");
        if (ip != null) {
            ipConnections.computeIfPresent(ip, (k, v) -> v <= 1 ? null : v - 1);
        }
    }

    @Override
    public void handleTransportError(WebSocketSession session, Throwable exception) {
        close(session, CloseStatus.SERVER_ERROR);
    }

    public boolean isOnline(Long userId) {
        WebSocketSession s = sessions.get(userId);
        return s != null && s.isOpen();
    }

    /**
     * 向指定用户推送消息。推送前复查会话有效性（exp/tokenVersion/账号状态），
     * 失效时不推送并关闭连接，返回 false。
     */
    public boolean sendToUser(Long userId, ObjectNode payload) {
        if (userId == null || payload == null) {
            return false;
        }
        WebSocketSession session = sessions.get(userId);
        if (session == null || !session.isOpen()) {
            return false;
        }
        if (!sessionValid(session, userId)) {
            return false;
        }
        send(session, payload);
        return true;
    }

    private void send(WebSocketSession session, ObjectNode node) {
        if (session == null || !session.isOpen()) {
            return;
        }
        try {
            synchronized (session) {
                session.sendMessage(new TextMessage(mapper.writeValueAsString(node)));
            }
        } catch (IOException e) {
            log.debug("WebSocket 发送失败: {}", e.getMessage());
        }
    }

    private ObjectNode error(String message) {
        ObjectNode node = mapper.createObjectNode();
        node.put("type", "error");
        node.put("message", message);
        return node;
    }

    private void close(WebSocketSession session, CloseStatus status) {
        try {
            if (session.isOpen()) {
                session.close(status);
            }
        } catch (IOException ignored) {
        }
    }

    private String clientIp(WebSocketSession session) {
        Object ip = session.getAttributes().get("ip");
        if (ip instanceof String s && !s.isBlank()) {
            return s;
        }
        return "unknown";
    }

    /** 注销/封禁/举报处罚/注销账号时立即关闭该用户的实时会话。 */
    public void closeUser(Long userId, String reason) {
        if (userId == null) {
            return;
        }
        WebSocketSession session = sessions.remove(userId);
        rateBuckets.remove(userId);
        identityCache.remove(userId);
        if (session != null) {
            log.info("ws_session_closed userId={} reason={}", userId, reason);
            close(session, CloseStatus.POLICY_VIOLATION);
        }
    }

    @PreDestroy
    public void shutdown() {
        scheduler.shutdownNow();
        sessions.values().forEach(s -> close(s, CloseStatus.SERVICE_RESTARTED));
    }
}
