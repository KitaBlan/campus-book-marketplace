package com.campus.bookmarket.dto;

import com.campus.bookmarket.entity.User;
import lombok.Data;

import java.time.LocalDateTime;

@Data
public class UserVO {

    private Long id;
    private String username;
    private String nickname;
    private String avatar;
    private String phone;
    private String email;
    private String role;
    private Integer creditScore;
    private Integer status;
    private String realName;
    private String realNameStatus;
    private Boolean verified;
    private LocalDateTime createdAt;

    public static UserVO from(User user) {
        UserVO vo = new UserVO();
        vo.id = user.getId();
        vo.username = user.getUsername();
        vo.nickname = user.getNickname();
        vo.avatar = user.getAvatar();
        vo.phone = user.getPhone();
        vo.email = user.getEmail();
        vo.role = user.getRole();
        vo.creditScore = user.getCreditScore();
        vo.status = user.getStatus();
        vo.realName = user.getRealName();
        vo.realNameStatus = user.getRealNameStatus();
        vo.verified = "verified".equals(user.getRealNameStatus());
        vo.createdAt = user.getCreatedAt();
        return vo;
    }
}
