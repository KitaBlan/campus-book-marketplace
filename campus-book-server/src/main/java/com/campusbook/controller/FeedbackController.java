package com.campusbook.controller;

import com.campusbook.common.Result;
import com.campusbook.entity.Feedback;
import com.campusbook.security.SecurityUtils;
import com.campusbook.service.FeedbackService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/feedback")
@RequiredArgsConstructor
public class FeedbackController {

    private final FeedbackService feedbackService;

    @PostMapping
    public Result<?> createFeedback(@RequestBody Feedback feedback) {
        Long userId = SecurityUtils.getCurrentUserId();
        return Result.success(feedbackService.createFeedback(userId, feedback));
    }

    @GetMapping("/admin")
    @PreAuthorize("hasRole('ADMIN')")
    public Result<?> getFeedbacks(@RequestParam(defaultValue = "1") int page,
                                  @RequestParam(defaultValue = "20") int pageSize,
                                  @RequestParam(required = false) String type,
                                  @RequestParam(required = false) String status) {
        return Result.success(feedbackService.getFeedbacks(page, pageSize, type, status));
    }

    @PutMapping("/admin/{id}/reply")
    @PreAuthorize("hasRole('ADMIN')")
    public Result<?> replyFeedback(@PathVariable Long id, @RequestBody Map<String, String> params) {
        String reply = params.get("reply");
        return Result.success(feedbackService.replyFeedback(id, reply));
    }

    @PutMapping("/admin/{id}/status")
    @PreAuthorize("hasRole('ADMIN')")
    public Result<?> updateStatus(@PathVariable Long id, @RequestBody Map<String, String> params) {
        feedbackService.updateStatus(id, params.get("status"));
        return Result.success();
    }
}
