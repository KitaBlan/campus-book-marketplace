package com.campus.bookmarket.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class AppealRequest {

    @NotBlank(message = "申诉对象类型不能为空")
    @Pattern(regexp = "^(book|review|message|user)$", message = "申诉对象类型不合法")
    private String targetType;

    @NotNull(message = "申诉对象不能为空")
    private Long targetId;

    @NotBlank(message = "申诉理由不能为空")
    @Size(max = 500, message = "申诉理由不能超过500字")
    private String reason;
}
