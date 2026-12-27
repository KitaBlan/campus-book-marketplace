package com.campus.bookmarket.dto;

import com.campus.bookmarket.entity.Review;
import lombok.Data;

import java.time.LocalDateTime;

@Data
public class ReviewVO {

    private Long id;
    private Long orderId;
    private Long fromUserId;
    private Long toUserId;
    private Integer rating;
    private String content;
    private LocalDateTime createdAt;
    private String fromUserName;
    private String fromUserAvatar;

    public static ReviewVO from(Review review) {
        ReviewVO vo = new ReviewVO();
        vo.id = review.getId();
        vo.orderId = review.getOrderId();
        vo.fromUserId = review.getFromUserId();
        vo.toUserId = review.getToUserId();
        vo.rating = review.getRating();
        vo.content = review.getContent();
        vo.createdAt = review.getCreatedAt();
        return vo;
    }
}
