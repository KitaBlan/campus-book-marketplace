package com.campus.bookmarket.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("refund_order")
public class RefundOrder {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String refundNo;

    private Long paymentId;

    private Long orderId;

    private Long afterSaleId;

    private Long buyerId;

    private BigDecimal amount;

    private String reason;

    private String status;

    private String providerRefundNo;

    private LocalDateTime refundedAt;

    private String failReason;

    private Integer retryCount;

    private LocalDateTime nextRetryAt;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createdAt;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updatedAt;
}
