package com.campus.bookmarket.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class ProfileUpdateRequest {

    @Size(max = 30, message = "昵称过长")
    private String nickname;

    @Size(max = 255, message = "头像地址过长")
    private String avatar;

    @Pattern(regexp = "^$|^1[3-9]\\d{9}$", message = "手机号格式不正确")
    private String phone;

    @Pattern(regexp = "^$|^\\d{6}$", message = "短信验证码为6位数字")
    private String smsCode;

    @Email(message = "邮箱格式不正确")
    private String email;

    @Size(max = 50, message = "姓名过长")
    private String realName;
}
