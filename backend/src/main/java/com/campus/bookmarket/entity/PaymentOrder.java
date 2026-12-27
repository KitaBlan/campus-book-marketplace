package com.campus.bookmarket.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("payment_order")
public class PaymentOrder {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String paymentNo;

    private Long orderId;

    private Long buyerId;

    private BigDecimal amount;

    private String channel;

    private String status;

    private String providerTradeNo;

    private String payUrl;

    private String clientIp;

    private LocalDateTime expireAt;

    private LocalDateTime paidAt;

    private LocalDateTime closedAt;

    private String failReason;

    private String callbackPayload;

    @Version
    private Integer version;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createdAt;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updatedAt;
}
