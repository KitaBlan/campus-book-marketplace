package com.campus.bookmarket.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.math.BigDecimal;

@Data
public class ArbitrateRequest {

    @NotBlank(message = "仲裁结论不能为空")
    @Pattern(regexp = "^(refund|partial_refund|reject)$", message = "仲裁结论不合法")
    private String result;

    @DecimalMin(value = "0.01", message = "退款金额必须大于0")
    private BigDecimal amount;

    @NotBlank(message = "仲裁说明不能为空")
    @Size(max = 500, message = "仲裁说明不能超过500字")
    private String note;
}
