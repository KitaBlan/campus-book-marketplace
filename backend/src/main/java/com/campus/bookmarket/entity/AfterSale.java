package com.campus.bookmarket.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("after_sale")
public class AfterSale {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String afterSaleNo;

    private Long orderId;

    private Long buyerId;

    private Long sellerId;

    private String type;

    private String reasonCode;

    private String description;

    private String evidenceJson;

    private BigDecimal amount;

    private String status;

    private String sellerReply;

    private String returnCarrier;

    private String returnTrackingNo;

    private String refundNo;

    private Long arbitratorId;

    private String arbitrateResult;

    private String arbitrateNote;

    private Integer moderationLevel;

    private String moderationNote;

    private LocalDateTime appliedAt;

    private LocalDateTime sellerHandledAt;

    private LocalDateTime escalatedAt;

    private LocalDateTime arbitratedAt;

    private LocalDateTime closedAt;

    @Version
    private Integer version;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createdAt;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updatedAt;
}
