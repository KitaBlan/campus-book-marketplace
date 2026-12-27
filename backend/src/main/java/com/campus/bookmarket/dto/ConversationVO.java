package com.campus.bookmarket.dto;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class ConversationVO {

    private Long peerId;
    private String peerName;
    private String peerAvatar;
    private String lastMessage;
    private LocalDateTime lastTime;
    private Long unreadCount;
}
