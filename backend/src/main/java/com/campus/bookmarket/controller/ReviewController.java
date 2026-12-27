package com.campus.bookmarket.controller;

import com.campus.bookmarket.common.Result;
import com.campus.bookmarket.dto.ReviewRequest;
import com.campus.bookmarket.dto.ReviewVO;
import com.campus.bookmarket.service.ReviewService;
import com.campus.bookmarket.util.CurrentUser;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/reviews")
@RequiredArgsConstructor
public class ReviewController {

    private final ReviewService reviewService;

    @PostMapping
    public Result<Void> create(@Valid @RequestBody ReviewRequest req) {
        reviewService.create(CurrentUser.id(), req);
        return Result.ok();
    }

    @GetMapping("/user/{userId}")
    public Result<List<ReviewVO>> byUser(@PathVariable Long userId) {
        return Result.ok(reviewService.byUser(userId));
    }

    @GetMapping("/book/{bookId}")
    public Result<List<ReviewVO>> byBook(@PathVariable Long bookId) {
        return Result.ok(reviewService.byBook(bookId));
    }

    @GetMapping("/stats/{userId}")
    public Result<Map<String, Object>> stats(@PathVariable Long userId) {
        return Result.ok(reviewService.stats(userId));
    }
}
