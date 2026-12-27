package com.campus.bookmarket.websocket;

import com.campus.bookmarket.entity.User;
import com.campus.bookmarket.mapper.UserMapper;
import com.campus.bookmarket.security.JwtUtil;
import com.campus.bookmarket.service.ChatService;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import io.jsonwebtoken.Claims;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;

import java.util.Date;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** B5：JWT 过期、tokenVersion 变更（改密/注销/封禁）后 WebSocket 会话必须失效。 */
class ChatWebSocketHandlerTest {

    private JwtUtil jwtUtil;
    private UserMapper userMapper;
    private ChatWebSocketHandler handler;
    private WebSocketSession session;
    private User user;

    @BeforeEach
    void setUp() {
        jwtUtil = mock(JwtUtil.class);
        userMapper = mock(UserMapper.class);
        handler = new ChatWebSocketHandler(jwtUtil, userMapper, mock(ChatService.class));
        ReflectionTestUtils.setField(handler, "revalidateSeconds", 60L);
        ReflectionTestUtils.setField(handler, "ratePerMinute", 30);
        ReflectionTestUtils.setField(handler, "maxConnectionsPerIp", 5);

        session = mock(WebSocketSession.class);
        Map<String, Object> attributes = new ConcurrentHashMap<>();
        when(session.getAttributes()).thenReturn(attributes);
        when(session.isOpen()).thenReturn(true);
        when(session.getId()).thenReturn("s1");

        user = new User();
        user.setId(7L);
        user.setStatus(1);
        user.setTokenVersion(1);
        when(userMapper.selectById(7L)).thenReturn(user);
        Claims claims = mock(Claims.class);
        when(claims.get("userId", Long.class)).thenReturn(7L);
        when(claims.get("tokenVersion", Integer.class)).thenReturn(1);
        when(claims.getExpiration()).thenReturn(new Date(System.currentTimeMillis() + 60_000));
        when(jwtUtil.parse("token")).thenReturn(claims);
    }

    @Test
    void handshakeAuthBindsSession() throws Exception {
        authenticate();
        assertThat(handler.isOnline(7L)).isTrue();
        verify(session, never()).close(any(CloseStatus.class));
    }

    @Test
    void expiredTokenClosesSessionOnNextMessage() throws Exception {
        authenticate();
        session.getAttributes().put("tokenExpireAt", System.currentTimeMillis() - 1_000);
        session.getAttributes().put("lastAuthCheck", System.currentTimeMillis());

        handler.handleTextMessage(session, new TextMessage("{\"type\":\"ping\"}"));

        verify(session).close(CloseStatus.POLICY_VIOLATION);
        assertThat(handler.isOnline(7L)).isFalse();
    }

    @Test
    void tokenVersionChangeClosesSessionOnRevalidation() throws Exception {
        authenticate();
        user.setTokenVersion(2);
        session.getAttributes().put("lastAuthCheck", 0L);

        handler.handleTextMessage(session, new TextMessage("{\"type\":\"ping\"}"));

        verify(session).close(CloseStatus.POLICY_VIOLATION);
        assertThat(handler.isOnline(7L)).isFalse();
    }

    @Test
    void disabledUserClosesSessionOnRevalidation() throws Exception {
        authenticate();
        user.setStatus(0);
        session.getAttributes().put("lastAuthCheck", 0L);

        handler.handleTextMessage(session, new TextMessage("{\"type\":\"ping\"}"));

        verify(session).close(CloseStatus.POLICY_VIOLATION);
        assertThat(handler.isOnline(7L)).isFalse();
    }

    @Test
    void closeUserEvictsActiveSession() throws Exception {
        authenticate();

        handler.closeUser(7L, "password_changed");

        verify(session).close(CloseStatus.POLICY_VIOLATION);
        assertThat(handler.isOnline(7L)).isFalse();
    }

    @Test
    void idleTimeoutClosesSessionOnSweep() throws Exception {
        authenticate();
        ReflectionTestUtils.setField(handler, "idleTimeoutSeconds", 60L);
        session.getAttributes().put("lastActiveAt", System.currentTimeMillis() - 120_000);
        session.getAttributes().put("lastAuthCheck", System.currentTimeMillis());

        handler.sweepSessions();

        verify(session).close(CloseStatus.POLICY_VIOLATION);
        assertThat(handler.isOnline(7L)).isFalse();
    }

    @Test
    void sweepClosesSessionChangedOnAnotherInstance() throws Exception {
        authenticate();
        // 模拟另一实例改密：数据库 tokenVersion 增加，本实例缓存过期后由定时扫描断开。
        user.setTokenVersion(2);
        ReflectionTestUtils.setField(handler, "userCacheSeconds", 0L);
        session.getAttributes().put("lastAuthCheck", 0L);

        handler.sweepSessions();

        verify(session).close(CloseStatus.POLICY_VIOLATION);
        assertThat(handler.isOnline(7L)).isFalse();
    }

    @Test
    void sendToUserSkipsExpiredSessionAndCloses() throws Exception {
        authenticate();
        session.getAttributes().put("tokenExpireAt", System.currentTimeMillis() - 1_000);
        ObjectNode payload = new ObjectMapper().createObjectNode().put("type", "chat").put("content", "hi");

        boolean delivered = handler.sendToUser(7L, payload);

        assertThat(delivered).isFalse();
        verify(session).close(CloseStatus.POLICY_VIOLATION);
        ArgumentCaptor<TextMessage> captor = ArgumentCaptor.forClass(TextMessage.class);
        verify(session, org.mockito.Mockito.atLeastOnce()).sendMessage(captor.capture());
        assertThat(captor.getAllValues()).noneMatch(m -> m.getPayload().contains("\"type\":\"chat\""));
    }

    @Test
    void sendToUserDeliversForValidSession() throws Exception {
        authenticate();
        ObjectNode payload = new ObjectMapper().createObjectNode().put("type", "chat").put("content", "hi");

        boolean delivered = handler.sendToUser(7L, payload);

        assertThat(delivered).isTrue();
        ArgumentCaptor<TextMessage> captor = ArgumentCaptor.forClass(TextMessage.class);
        verify(session, org.mockito.Mockito.atLeastOnce()).sendMessage(captor.capture());
        assertThat(captor.getAllValues()).anyMatch(m -> m.getPayload().contains("\"type\":\"chat\""));
    }

    private void authenticate() throws Exception {
        handler.handleTextMessage(session, new TextMessage("{\"type\":\"auth\",\"token\":\"token\"}"));
    }
}
