package com.campusbook.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.campusbook.entity.Feedback;

public interface FeedbackService {
    Feedback createFeedback(Long userId, Feedback feedback);
    IPage<Feedback> getFeedbacks(int page, int pageSize, String type, String status);
    Feedback replyFeedback(Long id, String reply);
    void updateStatus(Long id, String status);
}
