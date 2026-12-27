package com.campus.bookmarket.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class PaymentCreateRequest {

    @NotNull(message = "订单不能为空")
    private Long orderId;

    @Size(max = 20, message = "支付渠道不合法")
    private String channel;
}
