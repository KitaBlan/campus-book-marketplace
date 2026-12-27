package com.campus.bookmarket.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campus.bookmarket.common.BusinessException;
import com.campus.bookmarket.common.PageResult;
import com.campus.bookmarket.dto.AppealRequest;
import com.campus.bookmarket.dto.ReportRequest;
import com.campus.bookmarket.entity.*;
import com.campus.bookmarket.mapper.*;
import com.campus.bookmarket.util.SafeText;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class ReportService {

    private final ContentReportMapper reportMapper;
    private final ContentAppealMapper appealMapper;
    private final ReviewMapper reviewMapper;
    private final MessageMapper messageMapper;
    private final BookMapper bookMapper;
    private final UserMapper userMapper;
    private final ObjectMapper objectMapper;
    private final NotificationService notificationService;
    private final ModerationService moderationService;
    private final com.campus.bookmarket.security.JwtAuthenticationFilter jwtAuthenticationFilter;
    private final com.campus.bookmarket.websocket.ChatWebSocketHandler chatWebSocketHandler;

    @Transactional
    public ContentReport report(Long reporterId, ReportRequest req) {
        verifyTarget(req.getTargetType(), req.getTargetId());
        long duplicated = reportMapper.selectCount(new LambdaQueryWrapper<ContentReport>()
                .eq(ContentReport::getReporterId, reporterId)
                .eq(ContentReport::getTargetType, req.getTargetType())
                .eq(ContentReport::getTargetId, req.getTargetId())
                .eq(ContentReport::getStatus, "pending"));
        if (duplicated > 0) {
            throw new BusinessException(409, "你已举报过该内容，请等待处理");
        }
        ContentReport report = new ContentReport();
        report.setReporterId(reporterId);
        report.setTargetType(req.getTargetType());
        report.setTargetId(req.getTargetId());
        report.setReasonCode(req.getReasonCode());
        String description = SafeText.cleanAndTrim(req.getDescription());
        ModerationService.Result moderation = moderationService.checkForReview(description);
        if (moderation.action() == ModerationService.Action.REJECT) {
            throw new BusinessException(400, "举报描述包含违规内容，请修改后重试");
        }
        if (moderation.action() == ModerationService.Action.MANUAL_REVIEW) {
            log.info("report_description_pending_review reporterId={} target={}#{}",
                    reporterId, req.getTargetType(), req.getTargetId());
        }
        report.setDescription(description);
        report.setEvidenceJson(toJson(req.getImages()));
        report.setStatus("pending");
        reportMapper.insert(report);
        log.info("content_reported reportId={} targetType={} targetId={} reason={}",
                report.getId(), req.getTargetType(), req.getTargetId(), req.getReasonCode());
        return report;
    }

    public PageResult<ContentReport> myReports(Long userId, int page, int size) {
        Page<ContentReport> p = reportMapper.selectPage(new Page<>(page, size),
                new LambdaQueryWrapper<ContentReport>().eq(ContentReport::getReporterId, userId)
                        .orderByDesc(ContentReport::getCreatedAt));
        return PageResult.of(p.getRecords(), p.getTotal(), page, size);
    }

    public PageResult<ContentReport> adminList(String status, int page, int size) {
        LambdaQueryWrapper<ContentReport> qw = new LambdaQueryWrapper<ContentReport>()
                .orderByDesc(ContentReport::getCreatedAt);
        if (StringUtils.hasText(status) && !"all".equals(status)) {
            qw.eq(ContentReport::getStatus, status);
        }
        Page<ContentReport> p = reportMapper.selectPage(new Page<>(page, size), qw);
        return PageResult.of(p.getRecords(), p.getTotal(), page, size);
    }

    @Transactional
    public void handleReport(Long adminId, Long id, String action, String note) {
        ContentReport report = reportMapper.selectById(id);
        if (report == null) {
            throw new BusinessException(404, "举报记录不存在");
        }
        if (!"pending".equals(report.getStatus())) {
            throw new BusinessException(409, "该举报已处理");
        }
        report.setStatus("accept".equals(action) ? "accepted" : "rejected");
        report.setHandlerId(adminId);
        report.setHandleNote(SafeText.cleanAndTrim(note));
        report.setHandledAt(LocalDateTime.now());
        reportMapper.updateById(report);
        if ("accepted".equals(report.getStatus())) {
            takeDown(report.getTargetType(), report.getTargetId(), "举报成立：" + note);
        }
        notificationService.create(report.getReporterId(), "举报处理结果",
                "你对 " + report.getTargetType() + " #" + report.getTargetId() + " 的举报"
                        + ("accepted".equals(report.getStatus()) ? "已成立，内容已处理。" : "经核实未违规。"),
                "report", id);
    }

    @Transactional
    public ContentAppeal appeal(Long userId, AppealRequest req) {
        verifyTarget(req.getTargetType(), req.getTargetId());
        ContentAppeal appeal = new ContentAppeal();
        appeal.setUserId(userId);
        appeal.setTargetType(req.getTargetType());
        appeal.setTargetId(req.getTargetId());
        appeal.setReason(SafeText.cleanAndTrim(req.getReason()));
        appeal.setStatus("pending");
        appealMapper.insert(appeal);
        log.info("content_appealed appealId={} userId={} target={}#{}",
                appeal.getId(), userId, req.getTargetType(), req.getTargetId());
        return appeal;
    }

    public PageResult<ContentAppeal> myAppeals(Long userId, int page, int size) {
        Page<ContentAppeal> p = appealMapper.selectPage(new Page<>(page, size),
                new LambdaQueryWrapper<ContentAppeal>().eq(ContentAppeal::getUserId, userId)
                        .orderByDesc(ContentAppeal::getCreatedAt));
        return PageResult.of(p.getRecords(), p.getTotal(), page, size);
    }

    public PageResult<ContentAppeal> adminAppeals(String status, int page, int size) {
        LambdaQueryWrapper<ContentAppeal> qw = new LambdaQueryWrapper<ContentAppeal>()
                .orderByDesc(ContentAppeal::getCreatedAt);
        if (StringUtils.hasText(status) && !"all".equals(status)) {
            qw.eq(ContentAppeal::getStatus, status);
        }
        Page<ContentAppeal> p = appealMapper.selectPage(new Page<>(page, size), qw);
        return PageResult.of(p.getRecords(), p.getTotal(), page, size);
    }

    @Transactional
    public void handleAppeal(Long adminId, Long id, String action, String note) {
        ContentAppeal appeal = appealMapper.selectById(id);
        if (appeal == null) {
            throw new BusinessException(404, "申诉记录不存在");
        }
        if (!"pending".equals(appeal.getStatus())) {
            throw new BusinessException(409, "该申诉已处理");
        }
        appeal.setStatus("accept".equals(action) ? "accepted" : "rejected");
        appeal.setHandlerId(adminId);
        appeal.setHandleNote(SafeText.cleanAndTrim(note));
        appeal.setHandledAt(LocalDateTime.now());
        appealMapper.updateById(appeal);
        if ("accepted".equals(appeal.getStatus())) {
            restore(appeal.getTargetType(), appeal.getTargetId());
        }
        notificationService.create(appeal.getUserId(), "申诉处理结果",
                "你的申诉" + ("accepted".equals(appeal.getStatus()) ? "已通过，内容已恢复。" : "未通过。"),
                "appeal", id);
    }

    private void takeDown(String targetType, Long targetId, String note) {
        switch (targetType) {
            case "review" -> reviewMapper.update(null, new LambdaUpdateWrapper<Review>()
                    .eq(Review::getId, targetId)
                    .set(Review::getStatus, "rejected")
                    .set(Review::getModerationNote, note)
                    .set(Review::getModeratedAt, LocalDateTime.now()));
            case "message" -> messageMapper.update(null, new LambdaUpdateWrapper<Message>()
                    .eq(Message::getId, targetId)
                    .set(Message::getStatus, "censored"));
            case "book" -> {
                Book book = bookMapper.selectById(targetId);
                if (book != null) {
                    book.setStatus("off_shelf");
                    book.setRejectReason(note.length() > 200 ? note.substring(0, 200) : note);
                    bookMapper.updateById(book);
                }
            }
            case "user" -> {
                userMapper.update(null, new LambdaUpdateWrapper<User>()
                        .eq(User::getId, targetId)
                        .set(User::getStatus, 0)
                        .setSql("token_version = token_version + 1"));
                jwtAuthenticationFilter.evict(targetId);
                chatWebSocketHandler.closeUser(targetId, "report_ban");
            }
            default -> throw new BusinessException("不支持的举报对象类型");
        }
    }

    private void restore(String targetType, Long targetId) {
        switch (targetType) {
            case "review" -> reviewMapper.update(null, new LambdaUpdateWrapper<Review>()
                    .eq(Review::getId, targetId)
                    .set(Review::getStatus, "approved")
                    .set(Review::getModerationNote, "申诉通过，已恢复")
                    .set(Review::getModeratedAt, LocalDateTime.now()));
            case "message" -> messageMapper.update(null, new LambdaUpdateWrapper<Message>()
                    .eq(Message::getId, targetId)
                    .set(Message::getStatus, "approved"));
            case "book" -> {
                Book book = bookMapper.selectById(targetId);
                if (book != null) {
                    book.setStatus("pending");
                    book.setRejectReason(null);
                    bookMapper.updateById(book);
                }
            }
            case "user" -> userMapper.update(null, new LambdaUpdateWrapper<User>()
                    .eq(User::getId, targetId)
                    .set(User::getStatus, 1));
            default -> throw new BusinessException("不支持的申诉对象类型");
        }
    }

    private void verifyTarget(String type, Long id) {
        boolean exists = switch (type) {
            case "book" -> bookMapper.selectById(id) != null;
            case "review" -> reviewMapper.selectById(id) != null;
            case "message" -> messageMapper.selectById(id) != null;
            case "user" -> userMapper.selectById(id) != null;
            default -> throw new BusinessException("不支持的举报对象类型");
        };
        if (!exists) {
            throw new BusinessException(404, "举报对象不存在");
        }
    }

    private String toJson(List<String> images) {
        if (images == null || images.isEmpty()) {
            return null;
        }
        try {
            return objectMapper.writeValueAsString(images);
        } catch (Exception e) {
            throw new BusinessException(400, "凭证格式不正确");
        }
    }
}
