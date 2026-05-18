package com.campusbook.security;

import cn.hutool.json.JSONObject;
import cn.hutool.json.JSONUtil;
import com.campusbook.entity.Message;
import com.campusbook.service.ChatService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.TextWebSocketHandler;

import java.util.concurrent.ConcurrentHashMap;

@Slf4j
@Component
@RequiredArgsConstructor
public class ChatWebSocketHandler extends TextWebSocketHandler {

    private static final ConcurrentHashMap<Long, WebSocketSession> onlineUsers = new ConcurrentHashMap<>();
    private final ChatService chatService;

    public static WebSocketSession getSession(Long userId) {
        return onlineUsers.get(userId);
    }

    @Override
    public void afterConnectionEstablished(WebSocketSession session) {
        Long userId = (Long) session.getAttributes().get("userId");
        if (userId != null) {
            onlineUsers.put(userId, session);
            log.info("用户 {} 上线，当前在线: {}", userId, onlineUsers.size());
        }
    }

    @Override
    protected void handleTextMessage(WebSocketSession session, TextMessage textMessage) {
        try {
            Long fromId = (Long) session.getAttributes().get("userId");
            if (fromId == null) return;
            JSONObject json = JSONUtil.parseObj(textMessage.getPayload());
            Long toId = json.getLong("toId");
            String content = json.getStr("content");
            if (toId == null || content == null || content.trim().isEmpty()) return;
            String msgType = json.getStr("type", "text");

            Message message = new Message();
            message.setFromId(fromId);
            message.setToId(toId);
            message.setContent(content);
            message.setMsgType(msgType);
            chatService.save(message);

            WebSocketSession targetSession = onlineUsers.get(toId);
            if (targetSession != null && targetSession.isOpen()) {
                JSONObject payload = JSONUtil.createObj()
                        .set("fromId", fromId)
                        .set("toId", toId)
                        .set("content", content)
                        .set("type", msgType)
                        .set("timestamp", System.currentTimeMillis());
                targetSession.sendMessage(new TextMessage(payload.toString()));
            }
        } catch (Exception e) {
            log.error("消息处理失败", e);
        }
    }

    @Override
    public void afterConnectionClosed(WebSocketSession session, CloseStatus status) {
        Long userId = (Long) session.getAttributes().get("userId");
        if (userId != null) {
            onlineUsers.remove(userId, session);
            log.info("用户 {} 下线，当前在线: {}", userId, onlineUsers.size());
        }
    }
}
