package com.campusbook.service;

import com.campusbook.entity.Message;
import com.campusbook.vo.MessageVO;

import java.util.List;
import java.util.Map;

public interface ChatService {
    void sendMessage(Message message);
    List<MessageVO> getMessages(Long userId1, Long userId2, int page, int pageSize);
    List<Map<String, Object>> getConversations(Long userId);
    void markAsRead(Long fromId, Long toId);
    void save(Message message);
}
