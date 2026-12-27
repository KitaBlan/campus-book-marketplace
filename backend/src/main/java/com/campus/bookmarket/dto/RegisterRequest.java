package com.campus.bookmarket.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class RegisterRequest {

    @NotBlank(message = "用户名不能为空")
    @Pattern(regexp = "^[a-zA-Z0-9_]{4,20}$", message = "用户名需为4-20位字母、数字或下划线")
    private String username;

    @NotBlank(message = "密码不能为空")
    @Pattern(regexp = "^(?=.*[a-z])(?=.*[A-Z])(?=.*\\d).{8,20}$",
            message = "密码需8-20位，且包含大小写字母和数字")
    private String password;

    @Size(max = 30, message = "昵称过长")
    private String nickname;

    @NotBlank(message = "手机号不能为空")
    @Pattern(regexp = "^1[3-9]\\d{9}$", message = "手机号格式不正确")
    private String phone;

    @NotBlank(message = "短信验证码不能为空")
    @Pattern(regexp = "^\\d{6}$", message = "短信验证码为6位数字")
    private String smsCode;

    @Email(message = "邮箱格式不正确")
    private String email;

    /** 用户显式勾选同意《用户协议》与《隐私政策》，默认不勾选，由服务端强制校验。 */
    @NotNull(message = "请先阅读并同意用户协议和隐私政策")
    private Boolean acceptTerms;
}
