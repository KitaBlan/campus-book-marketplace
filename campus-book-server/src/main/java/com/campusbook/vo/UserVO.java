package com.campusbook.vo;

import lombok.Data;
import java.time.LocalDateTime;

@Data
public class UserVO {
    private Long id;
    private String username;
    private String nickname;
    private String phone;
    private String email;
    private String avatar;
    private String studentId;
    private String realName;
    private Integer creditScore;
    private String role;
    private Integer status;
    private LocalDateTime createTime;
}
