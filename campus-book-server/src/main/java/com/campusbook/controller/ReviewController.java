package com.campusbook.controller;

import com.campusbook.common.Result;
import com.campusbook.dto.ReviewDTO;
import com.campusbook.security.SecurityUtils;
import com.campusbook.service.ReviewService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/review")
@RequiredArgsConstructor
public class ReviewController {

    private final ReviewService reviewService;

    @PostMapping
    public Result<?> createReview(@Valid @RequestBody ReviewDTO dto) {
        if (SecurityUtils.isAdmin()) {
            return Result.error(403, "管理员不能评价商品，请使用普通用户账号");
        }
        Long userId = SecurityUtils.getCurrentUserId();
        reviewService.createReview(userId, dto);
        return Result.success();
    }

    @GetMapping("/user/{userId}")
    public Result<?> getUserReviews(@PathVariable Long userId) {
        return Result.success(reviewService.getUserReviews(userId));
    }

    @GetMapping("/order/{orderId}")
    public Result<?> getReviewByOrderId(@PathVariable Long orderId) {
        Long userId = SecurityUtils.getCurrentUserId();
        return Result.success(reviewService.getReviewByOrderId(orderId, userId));
    }

}
