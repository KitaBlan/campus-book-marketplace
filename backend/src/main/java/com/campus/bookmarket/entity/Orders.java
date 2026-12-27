package com.campus.bookmarket.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("orders")
public class Orders {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String orderNo;

    private Long buyerId;

    private Long sellerId;

    private Long bookId;

    private String bookTitle;

    private String coverImage;

    private BigDecimal amount;

    private String status;

    /** 实际入账的支付单号，用于识别同一订单的第二笔成功支付。 */
    private String payPaymentNo;

    private String remark;

    private Long addressId;

    private String receiverName;

    private String receiverPhone;

    private String receiverRegion;

    private String receiverDetail;

    private LocalDateTime payDeadline;

    private String closeReason;

    private String afterSaleStatus;

    private LocalDateTime payTime;

    private LocalDateTime shipTime;

    private LocalDateTime receiveTime;

    private LocalDateTime completeTime;

    private LocalDateTime cancelTime;

    private String cancelReason;

    @Version
    private Integer version;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createdAt;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updatedAt;
}
