package com.campus.bookmarket.controller;

import com.campus.bookmarket.common.Result;
import com.campus.bookmarket.dto.ConversationVO;
import com.campus.bookmarket.entity.Message;
import com.campus.bookmarket.service.ChatService;
import com.campus.bookmarket.util.CurrentUser;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/chat")
@RequiredArgsConstructor
public class ChatController {

    private final ChatService chatService;

    @GetMapping("/conversations")
    public Result<List<ConversationVO>> conversations() {
        return Result.ok(chatService.conversations(CurrentUser.id()));
    }

    @GetMapping("/messages/{peerId}")
    public Result<List<Message>> messages(@PathVariable Long peerId) {
        return Result.ok(chatService.history(CurrentUser.id(), peerId));
    }

    @GetMapping("/unread")
    public Result<Long> unread() {
        return Result.ok(chatService.unreadCount(CurrentUser.id()));
    }

    @PostMapping("/read/{peerId}")
    public Result<Void> read(@PathVariable Long peerId) {
        chatService.markRead(CurrentUser.id(), peerId);
        return Result.ok();
    }
}
