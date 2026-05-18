package com.campusbook.vo;

import lombok.Data;
import java.time.LocalDateTime;

@Data
public class MessageVO {
    private Long id;
    private Long fromId;
    private Long toId;
    private String content;
    private String msgType;
    private Integer isRead;
    private LocalDateTime createTime;
    private String fromName;
    private String fromAvatar;
}
