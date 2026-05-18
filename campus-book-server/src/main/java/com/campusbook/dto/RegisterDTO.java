package com.campusbook.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class RegisterDTO {
    @NotBlank(message = "用户名不能为空")
    private String username;

    @NotBlank(message = "密码不能为空")
    @jakarta.validation.constraints.Size(min = 8, message = "密码长度至少8位")
    @jakarta.validation.constraints.Pattern(regexp = "^(?=.*[a-z])(?=.*[A-Z])(?=.*\\d).+$",
            message = "密码需包含大小写字母和数字")
    private String password;

    private String phone;

    private String email;

    private String nickname;
}
