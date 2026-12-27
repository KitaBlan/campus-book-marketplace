package com.campus.bookmarket.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("after_sale_event")
public class AfterSaleEvent {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long afterSaleId;

    private Long actorId;

    private String actorRole;

    private String action;

    private String content;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createdAt;
}
