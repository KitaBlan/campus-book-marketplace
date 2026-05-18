package com.campusbook.service;

import com.campusbook.dto.ReviewDTO;
import com.campusbook.vo.ReviewVO;

import java.util.List;

public interface ReviewService {
    void createReview(Long reviewerId, ReviewDTO dto);
    List<ReviewVO> getUserReviews(Long userId);
    ReviewVO getReviewByOrderId(Long orderId, Long reviewerId);
    ReviewVO getReviewByOrderId(Long orderId);
    Integer calculateCreditScore(Long userId);
}
