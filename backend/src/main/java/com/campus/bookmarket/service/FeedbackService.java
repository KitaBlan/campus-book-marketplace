package com.campus.bookmarket.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campus.bookmarket.common.PageResult;
import com.campus.bookmarket.dto.FeedbackRequest;
import com.campus.bookmarket.entity.Feedback;
import com.campus.bookmarket.mapper.FeedbackMapper;
import com.campus.bookmarket.util.SafeText;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

@Service
@RequiredArgsConstructor
public class FeedbackService {

    private final FeedbackMapper feedbackMapper;

    public void submit(Long userId, FeedbackRequest req) {
        Feedback feedback = new Feedback();
        feedback.setUserId(userId);
        feedback.setType(SafeText.cleanAndTrim(req.getType()));
        feedback.setContent(SafeText.clean(req.getContent()));
        feedback.setContact(SafeText.cleanAndTrim(req.getContact()));
        feedback.setStatus("pending");
        feedbackMapper.insert(feedback);
    }

    public PageResult<Feedback> myList(Long userId, int page, int size) {
        Page<Feedback> p = feedbackMapper.selectPage(new Page<>(page, size),
                new LambdaQueryWrapper<Feedback>().eq(Feedback::getUserId, userId)
                        .orderByDesc(Feedback::getCreatedAt));
        return PageResult.of(p.getRecords(), p.getTotal(), page, size);
    }

    public PageResult<Feedback> adminList(int page, int size, String status) {
        LambdaQueryWrapper<Feedback> qw = new LambdaQueryWrapper<Feedback>()
                .orderByDesc(Feedback::getCreatedAt);
        if (StringUtils.hasText(status)) {
            qw.eq(Feedback::getStatus, status);
        }
        Page<Feedback> p = feedbackMapper.selectPage(new Page<>(page, size), qw);
        return PageResult.of(p.getRecords(), p.getTotal(), page, size);
    }

    public void reply(Long id, String reply, String status) {
        feedbackMapper.update(null, new LambdaUpdateWrapper<Feedback>()
                .eq(Feedback::getId, id)
                .set(Feedback::getReply, SafeText.clean(reply))
                .set(Feedback::getStatus, StringUtils.hasText(status) ? status : "processed"));
    }
}
