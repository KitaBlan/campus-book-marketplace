package com.campus.bookmarket.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("user_consent")
public class UserConsent {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long userId;

    private String policyType;

    private String policyVersion;

    private String action;

    private String ip;

    private String userAgent;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createdAt;
}
