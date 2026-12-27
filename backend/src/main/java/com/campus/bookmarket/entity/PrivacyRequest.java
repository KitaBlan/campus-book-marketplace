package com.campus.bookmarket.entity;

import com.baomidou.mybatisplus.annotation.*;
import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("privacy_request")
public class PrivacyRequest {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String requestNo;

    private Long userId;

    private String type;

    private String status;

    private String detail;

    @JsonIgnore
    private String payload;

    private LocalDateTime expiresAt;

    private String errorMessage;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createdAt;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updatedAt;

    private LocalDateTime processedAt;
}
