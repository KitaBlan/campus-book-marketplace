package com.campus.bookmarket.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("shipment_track")
public class ShipmentTrack {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long shipmentId;

    private String status;

    private String description;

    private String location;

    private LocalDateTime occurredAt;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createdAt;
}
