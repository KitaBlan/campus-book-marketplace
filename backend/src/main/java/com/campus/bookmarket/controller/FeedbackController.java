package com.campus.bookmarket.controller;

import com.campus.bookmarket.common.PageResult;
import com.campus.bookmarket.common.Result;
import com.campus.bookmarket.dto.FeedbackRequest;
import com.campus.bookmarket.entity.Feedback;
import com.campus.bookmarket.service.FeedbackService;
import com.campus.bookmarket.util.CurrentUser;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/feedback")
@RequiredArgsConstructor
public class FeedbackController {

    private final FeedbackService feedbackService;

    @PostMapping
    public Result<Void> submit(@Valid @RequestBody FeedbackRequest req) {
        feedbackService.submit(CurrentUser.id(), req);
        return Result.ok();
    }

    @GetMapping("/my")
    public Result<PageResult<Feedback>> my(@RequestParam(defaultValue = "1") int page,
                                           @RequestParam(defaultValue = "10") int size) {
        return Result.ok(feedbackService.myList(CurrentUser.id(), page, size));
    }
}
