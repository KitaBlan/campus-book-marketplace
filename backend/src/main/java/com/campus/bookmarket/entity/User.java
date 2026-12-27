package com.campus.bookmarket.entity;

import com.baomidou.mybatisplus.annotation.*;
import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("user")
public class User {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String username;

    @JsonIgnore
    private String password;

    private String nickname;

    private String avatar;

    private String avatarModerationStatus;

    private String phone;

    private String email;

    private String role;

    private Integer creditScore;

    private Integer status;

    private String realName;

    private String realNameStatus;

    private LocalDateTime realNameVerifiedAt;

    private String privacyConsentVersion;

    private String termsConsentVersion;

    @JsonIgnore
    private Integer tokenVersion;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createdAt;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updatedAt;

    @TableLogic
    @JsonIgnore
    private Integer deleted;

    @JsonIgnore
    private LocalDateTime deletedAt;
}
