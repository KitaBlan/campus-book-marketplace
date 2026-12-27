package com.campus.bookmarket.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class AddressRequest {

    @NotBlank(message = "收件人不能为空")
    @Size(max = 50, message = "收件人过长")
    private String receiver;

    @NotBlank(message = "手机号不能为空")
    @Pattern(regexp = "^1[3-9]\\d{9}$", message = "手机号格式不正确")
    private String phone;

    @NotBlank(message = "地区不能为空")
    private String region;

    @NotBlank(message = "详细地址不能为空")
    private String detail;

    private Boolean isDefault;
}
