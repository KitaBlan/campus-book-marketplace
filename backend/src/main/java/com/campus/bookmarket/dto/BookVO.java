package com.campus.bookmarket.dto;

import com.campus.bookmarket.entity.Book;
import lombok.Data;
import org.springframework.beans.BeanUtils;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Data
public class BookVO {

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
    private String categoryName;
    private String description;
    private String coverImage;
    private List<String> images;
    private Long sellerId;
    private String status;
    private String rejectReason;
    private Integer viewCount;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    private String sellerNickname;
    private String sellerAvatar;
    private Integer sellerCreditScore;
    private String sellerPhoneMasked;
    private Integer sellerBookCount;
    private Integer sellerReviewCount;
    private Boolean owner;
    private Boolean favorited;

    public static BookVO from(Book book) {
        BookVO vo = new BookVO();
        BeanUtils.copyProperties(book, vo);
        return vo;
    }
}
