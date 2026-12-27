package com.campus.bookmarket.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.campus.bookmarket.common.BusinessException;
import com.campus.bookmarket.dto.ConversationVO;
import com.campus.bookmarket.entity.Message;
import com.campus.bookmarket.entity.User;
import com.campus.bookmarket.mapper.MessageMapper;
import com.campus.bookmarket.mapper.UserMapper;
import com.campus.bookmarket.util.SafeText;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class ChatService {

    private final MessageMapper messageMapper;
    private final UserMapper userMapper;
    private final ModerationService moderationService;

    public Message save(Long fromId, Long toId, String rawContent) {
        if (fromId.equals(toId)) {
            throw new BusinessException("不能给自己发送消息");
        }
        if (toId == null || userMapper.selectById(toId) == null) {
            throw new BusinessException("接收方不存在");
        }
        if (rawContent == null || rawContent.isBlank()) {
            throw new BusinessException("消息内容不能为空");
        }
        if (rawContent.length() > 2000) {
            throw new BusinessException("消息内容不能超过2000字");
        }
        ModerationService.Result moderation = moderationService.checkForChat(rawContent);
        if (moderation.action() == ModerationService.Action.REJECT) {
            throw new BusinessException(400, "消息包含敏感内容，已被拦截");
        }
        Message message = new Message();
        message.setFromId(fromId);
        message.setToId(toId);
        message.setContent(SafeText.clean(rawContent.trim()));
        message.setStatus("approved");
        message.setIsRead(0);
        messageMapper.insert(message);
        return message;
    }

    public List<Message> history(Long userId, Long peerId) {
        List<Message> messages = messageMapper.selectList(new LambdaQueryWrapper<Message>()
                .and(w -> w.eq(Message::getFromId, userId).eq(Message::getToId, peerId))
                .or(w -> w.eq(Message::getFromId, peerId).eq(Message::getToId, userId))
                .ne(Message::getStatus, "censored")
                .orderByAsc(Message::getId)
                .last("LIMIT 300"));
        messageMapper.update(null, new LambdaUpdateWrapper<Message>()
                .eq(Message::getFromId, peerId).eq(Message::getToId, userId).eq(Message::getIsRead, 0)
                .set(Message::getIsRead, 1));
        return messages;
    }

    public List<ConversationVO> conversations(Long userId) {
        List<Map<String, Object>> peers = messageMapper.conversationPeers(userId);
        if (peers.isEmpty()) {
            return List.of();
        }
        Map<Long, Long> unread = messageMapper.unreadByPeer(userId).stream()
                .collect(Collectors.toMap(m -> ((Number) m.get("peerId")).longValue(),
                        m -> ((Number) m.get("cnt")).longValue()));
        List<Long> peerIds = peers.stream().map(p -> ((Number) p.get("peerId")).longValue()).toList();
        Map<Long, User> users = userMapper.selectBatchIds(peerIds).stream()
                .collect(Collectors.toMap(User::getId, u -> u));
        Map<Long, Message> lastMessages = new HashMap<>();
        List<Long> maxIds = peers.stream().map(p -> ((Number) p.get("maxId")).longValue()).toList();
        messageMapper.selectBatchIds(maxIds).forEach(m -> lastMessages.put(m.getId(), m));

        List<ConversationVO> result = new ArrayList<>();
        for (Map<String, Object> peer : peers) {
            Long peerId = ((Number) peer.get("peerId")).longValue();
            Long maxId = ((Number) peer.get("maxId")).longValue();
            Message last = lastMessages.get(maxId);
            if (last == null) {
                continue;
            }
            User user = users.get(peerId);
            ConversationVO vo = new ConversationVO();
            vo.setPeerId(peerId);
            vo.setPeerName(user == null ? "已注销用户" : user.getNickname());
            vo.setPeerAvatar(user == null ? null : user.getAvatar());
            vo.setLastMessage("censored".equals(last.getStatus()) ? "该消息已被屏蔽" : last.getContent());
            vo.setLastTime(last.getCreatedAt());
            vo.setUnreadCount(unread.getOrDefault(peerId, 0L));
            result.add(vo);
        }
        return result;
    }

    public long unreadCount(Long userId) {
        return messageMapper.countUnread(userId);
    }

    public void markRead(Long userId, Long peerId) {
        messageMapper.update(null, new LambdaUpdateWrapper<Message>()
                .eq(Message::getFromId, peerId).eq(Message::getToId, userId).eq(Message::getIsRead, 0)
                .set(Message::getIsRead, 1));
    }
}
