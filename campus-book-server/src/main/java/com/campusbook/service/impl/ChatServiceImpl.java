package com.campusbook.service.impl;

import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.campusbook.entity.Message;
import com.campusbook.mapper.MessageMapper;
import com.campusbook.mapper.UserMapper;
import com.campusbook.service.ChatService;
import com.campusbook.vo.MessageVO;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class ChatServiceImpl implements ChatService {

    private final MessageMapper messageMapper;
    private final UserMapper userMapper;

    @Override
    public void sendMessage(Message message) {
        message.setIsRead(0);
        messageMapper.insert(message);
    }

    @Override
    public List<MessageVO> getMessages(Long userId1, Long userId2, int page, int pageSize) {
        // Mark messages from userId2 to userId1 as read
        markAsRead(userId2, userId1);

        int offset = (page - 1) * pageSize;
        List<Message> messages = messageMapper.getMessages(userId1, userId2, pageSize, offset);
        List<MessageVO> result = new ArrayList<>();

        // Reverse to get chronological order
        java.util.Collections.reverse(messages);

        for (Message msg : messages) {
            MessageVO vo = new MessageVO();
            BeanUtils.copyProperties(msg, vo);

            var sender = userMapper.selectById(msg.getFromId());
            if (sender != null) {
                vo.setFromName(sender.getNickname());
                vo.setFromAvatar(sender.getAvatar());
            }

            result.add(vo);
        }
        return result;
    }

    @Override
    public List<Map<String, Object>> getConversations(Long userId) {
        return messageMapper.getConversations(userId);
    }

    @Override
    public void markAsRead(Long fromId, Long toId) {
        LambdaUpdateWrapper<Message> wrapper = new LambdaUpdateWrapper<Message>()
                .eq(Message::getFromId, fromId)
                .eq(Message::getToId, toId)
                .eq(Message::getIsRead, 0)
                .set(Message::getIsRead, 1);
        messageMapper.update(null, wrapper);
    }

    @Override
    public void save(Message message) {
        message.setIsRead(0);
        messageMapper.insert(message);
    }
}
