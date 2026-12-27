package com.campus.bookmarket.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class HandleContentRequest {

    @NotBlank(message = "处理动作不能为空")
    @Pattern(regexp = "^(accept|reject)$", message = "处理动作不合法")
    private String action;

    @Size(max = 500, message = "处理说明不能超过500字")
    private String note;
}
