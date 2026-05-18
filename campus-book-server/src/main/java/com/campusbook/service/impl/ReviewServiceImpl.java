package com.campusbook.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.campusbook.common.BusinessException;
import com.campusbook.dto.ReviewDTO;
import com.campusbook.entity.Order;
import com.campusbook.entity.Review;
import com.campusbook.entity.User;
import com.campusbook.mapper.OrderMapper;
import com.campusbook.mapper.ReviewMapper;
import com.campusbook.mapper.UserMapper;
import com.campusbook.service.ReviewService;
import com.campusbook.vo.ReviewVO;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Service
@RequiredArgsConstructor
public class ReviewServiceImpl implements ReviewService {

    private final ReviewMapper reviewMapper;
    private final OrderMapper orderMapper;
    private final UserMapper userMapper;

    @Override
    @Transactional
    public void createReview(Long reviewerId, ReviewDTO dto) {
        Order order = orderMapper.selectById(dto.getOrderId());
        if (order == null) {
            throw new BusinessException(404, "订单不存在");
        }

        // Verify user is buyer or seller of the order
        if (!order.getBuyerId().equals(reviewerId) && !order.getSellerId().equals(reviewerId)) {
            throw new BusinessException(403, "无权评价该订单");
        }

        // Verify order is completed
        if (!"completed".equals(order.getStatus())) {
            throw new BusinessException(400, "订单未完成，无法评价");
        }

        // Prevent duplicate review
        LambdaQueryWrapper<Review> duplicateCheck = new LambdaQueryWrapper<Review>()
                .eq(Review::getOrderId, dto.getOrderId())
                .eq(Review::getReviewerId, reviewerId);
        if (reviewMapper.selectCount(duplicateCheck) > 0) {
            throw new BusinessException(400, "您已评价过该订单");
        }

        // Determine target user
        Long targetUserId = order.getBuyerId().equals(reviewerId) ? order.getSellerId() : order.getBuyerId();

        // Create review
        Review review = new Review();
        review.setOrderId(dto.getOrderId());
        review.setReviewerId(reviewerId);
        review.setTargetUserId(targetUserId);
        review.setRating(dto.getRating());
        review.setContent(dto.getContent());
        review.setCreateTime(LocalDateTime.now());
        reviewMapper.insert(review);

        // Update target user credit score
        Integer newScore = calculateCreditScore(targetUserId);
        User targetUser = userMapper.selectById(targetUserId);
        if (targetUser != null) {
            targetUser.setCreditScore(newScore);
            userMapper.updateById(targetUser);
        }
    }

    @Override
    public List<ReviewVO> getUserReviews(Long userId) {
        List<Review> reviews = reviewMapper.findByTargetUserId(userId);
        List<ReviewVO> result = new ArrayList<>();

        for (Review review : reviews) {
            ReviewVO vo = new ReviewVO();
            BeanUtils.copyProperties(review, vo);

            // Get reviewer info
            User reviewer = userMapper.selectById(review.getReviewerId());
            if (reviewer != null) {
                vo.setReviewerName(reviewer.getNickname());
                vo.setReviewerAvatar(reviewer.getAvatar());
            }

            result.add(vo);
        }
        return result;
    }

    @Override
    public Integer calculateCreditScore(Long userId) {
        LambdaQueryWrapper<Review> reviewQuery = new LambdaQueryWrapper<Review>()
                .eq(Review::getTargetUserId, userId);
        List<Review> reviews = reviewMapper.selectList(reviewQuery);

        if (reviews.isEmpty()) {
            return 60;
        }

        // Count ratings
        long goodCount = reviews.stream().filter(r -> r.getRating() >= 4).count();
        long totalCount = reviews.size();
        double goodRate = totalCount > 0 ? (double) goodCount / totalCount : 0;

        // Get user info
        User user = userMapper.selectById(userId);

        // Calculate score: 60 base + goodRate*30 + tradeCount*2(capped at 20) + verified?10:0 - complaints*5
        int score = 60;
        score += (int) (goodRate * 30);
        score += Math.min((int) totalCount * 2, 20);

        if (user != null && user.getRealName() != null && !user.getRealName().isEmpty()) {
            score += 10;
        }

        // Count negative ratings as "complaints"
        long negativeCount = reviews.stream().filter(r -> r.getRating() <= 2).count();
        score -= (int) negativeCount * 5;

        return Math.max(0, Math.min(100, score));
    }

    @Override
    public ReviewVO getReviewByOrderId(Long orderId, Long reviewerId) {
        Review review = reviewMapper.findByOrderIdAndReviewerId(orderId, reviewerId);
        if (review == null) return null;
        return toReviewVO(review);
    }

    @Override
    public ReviewVO getReviewByOrderId(Long orderId) {
        Review review = reviewMapper.findByOrderId(orderId);
        if (review == null) return null;
        return toReviewVO(review);
    }

    private ReviewVO toReviewVO(Review review) {
        ReviewVO vo = new ReviewVO();
        BeanUtils.copyProperties(review, vo);
        User reviewer = userMapper.selectById(review.getReviewerId());
        if (reviewer != null) {
            vo.setReviewerName(reviewer.getNickname());
            vo.setReviewerAvatar(reviewer.getAvatar());
        }
        return vo;
    }
}
