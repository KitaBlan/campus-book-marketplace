package com.campusbook.vo;

import lombok.Data;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Data
public class BookVO {
    private Long id;
    private String title;
    private String author;
    private String isbn;
    private BigDecimal originalPrice;
    private BigDecimal price;
    private Integer conditionLevel;
    private Integer categoryId;
    private String description;
    private String coverImage;
    private String status;
    private String rejectReason;
    private Long userId;
    private Integer viewCount;
    private Integer favCount;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;

    private String sellerName;
    private String sellerAvatar;
    private Integer sellerCreditScore;
    private String categoryName;
    private List<String> imageUrls;
}
