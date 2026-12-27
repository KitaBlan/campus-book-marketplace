package com.campus.bookmarket.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("sms_code")
public class SmsCode {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String phone;

    private String scene;

    private String codeHash;

    private LocalDateTime expiresAt;

    private Integer used;

    private Integer attempts;

    private String requestIp;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createdAt;
}
