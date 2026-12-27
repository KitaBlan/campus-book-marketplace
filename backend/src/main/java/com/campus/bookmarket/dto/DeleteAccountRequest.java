package com.campus.bookmarket.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class DeleteAccountRequest {

    @NotBlank(message = "请输入登录密码确认注销")
    private String password;

    @Size(max = 200, message = "注销原因不能超过200字")
    private String reason;
}
