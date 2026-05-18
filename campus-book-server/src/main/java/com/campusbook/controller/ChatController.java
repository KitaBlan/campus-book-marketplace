package com.campusbook.controller;

import com.campusbook.common.Result;
import com.campusbook.entity.Message;
import com.campusbook.security.SecurityUtils;
import com.campusbook.service.ChatService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/chat")
@RequiredArgsConstructor
public class ChatController {

    private final ChatService chatService;

    @GetMapping("/conversations")
    public Result<?> getConversations() {
        Long userId = SecurityUtils.getCurrentUserId();
        return Result.success(chatService.getConversations(userId));
    }

    @GetMapping("/messages/{userId}")
    public Result<?> getMessages(@PathVariable Long userId,
                                  @RequestParam(defaultValue = "1") int page,
                                  @RequestParam(defaultValue = "20") int pageSize) {
        Long currentUserId = SecurityUtils.getCurrentUserId();
        return Result.success(chatService.getMessages(currentUserId, userId, page, pageSize));
    }

    @PostMapping("/send")
    public Result<?> sendMessage(@RequestBody Map<String, Object> params) {
        Long fromId = SecurityUtils.getCurrentUserId();
        Object toIdObj = params.get("toId");
        if (toIdObj == null) {
            return Result.error(400, "接收者ID不能为空");
        }
        Long toId = Long.valueOf(toIdObj.toString());
        String content = (String) params.get("content");
        if (content == null || content.trim().isEmpty()) {
            return Result.error(400, "消息内容不能为空");
        }
        String msgType = (String) params.getOrDefault("type", "text");

        Message message = new Message();
        message.setFromId(fromId);
        message.setToId(toId);
        message.setContent(content);
        message.setMsgType(msgType);

        chatService.sendMessage(message);
        return Result.success();
    }

}
