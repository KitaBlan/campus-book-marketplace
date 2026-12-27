package com.campus.bookmarket.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("book")
public class Book {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String title;

    private String author;

    private String isbn;

    private String publisher;

    private String major;

    private String course;

    private BigDecimal originalPrice;

    private BigDecimal price;

    private Integer conditionLevel;

    private Integer categoryId;

    private String description;

    private String coverImage;

    private Long sellerId;

    private String status;

    private String rejectReason;

    private Integer moderationLevel;

    private String moderationNote;

    private Integer viewCount;

    @Version
    private Integer version;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createdAt;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updatedAt;

    @TableLogic
    private Integer deleted;
}
