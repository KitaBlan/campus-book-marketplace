package com.campusbook.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campusbook.common.BusinessException;
import com.campusbook.entity.Feedback;
import com.campusbook.mapper.FeedbackMapper;
import com.campusbook.service.FeedbackService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
public class FeedbackServiceImpl implements FeedbackService {

    private final FeedbackMapper feedbackMapper;

    @Override
    public Feedback createFeedback(Long userId, Feedback feedback) {
        feedback.setUserId(userId);
        feedback.setStatus("pending");
        feedback.setCreateTime(LocalDateTime.now());
        feedbackMapper.insert(feedback);
        return feedback;
    }

    @Override
    public IPage<Feedback> getFeedbacks(int page, int pageSize, String type, String status) {
        Page<Feedback> pageObj = new Page<>(page, pageSize);
        LambdaQueryWrapper<Feedback> wrapper = new LambdaQueryWrapper<Feedback>()
                .orderByDesc(Feedback::getCreateTime);
        if (type != null && !type.isEmpty()) {
            wrapper.eq(Feedback::getType, type);
        }
        if (status != null && !status.isEmpty()) {
            wrapper.eq(Feedback::getStatus, status);
        }
        return feedbackMapper.selectPage(pageObj, wrapper);
    }

    @Override
    public Feedback replyFeedback(Long id, String reply) {
        Feedback feedback = feedbackMapper.selectById(id);
        if (feedback == null) {
            throw new BusinessException(404, "反馈不存在");
        }
        feedback.setReply(reply);
        feedback.setStatus("resolved");
        feedbackMapper.updateById(feedback);
        return feedback;
    }

    @Override
    public void updateStatus(Long id, String status) {
        Feedback feedback = feedbackMapper.selectById(id);
        if (feedback == null) {
            throw new BusinessException(404, "反馈不存在");
        }
        feedback.setStatus(status);
        feedbackMapper.updateById(feedback);
    }
}
