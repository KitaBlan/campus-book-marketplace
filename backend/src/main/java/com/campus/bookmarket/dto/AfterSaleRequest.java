package com.campus.bookmarket.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.math.BigDecimal;
import java.util.List;

@Data
public class AfterSaleRequest {

    @NotNull(message = "订单不能为空")
    private Long orderId;

    @NotBlank(message = "售后类型不能为空")
    private String type;

    @NotBlank(message = "售后原因不能为空")
    private String reasonCode;

    @Size(max = 1000, message = "问题描述不能超过1000字")
    private String description;

    @DecimalMin(value = "0.01", message = "退款金额必须大于0")
    private BigDecimal amount;

    @Size(max = 9, message = "最多上传9张凭证")
    private List<String> images;
}
