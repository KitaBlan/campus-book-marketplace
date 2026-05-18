package com.campusbook.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.time.LocalDateTime;

@Data
@TableName("book_image")
public class BookImage {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long bookId;
    private String imageUrl;
    private Integer sortOrder;
    private LocalDateTime createTime;
}
