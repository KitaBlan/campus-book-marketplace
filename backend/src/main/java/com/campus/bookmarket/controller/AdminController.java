package com.campus.bookmarket.controller;

import com.campus.bookmarket.common.PageResult;
import com.campus.bookmarket.common.Result;
import com.campus.bookmarket.dto.*;
import com.campus.bookmarket.entity.Announcement;
import com.campus.bookmarket.entity.AuditLog;
import com.campus.bookmarket.entity.BookCategory;
import com.campus.bookmarket.entity.Feedback;
import com.campus.bookmarket.service.*;
import com.campus.bookmarket.util.CurrentUser;
import com.campus.bookmarket.util.IpUtil;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/admin")
@RequiredArgsConstructor
@PreAuthorize("hasRole('ADMIN')")
public class AdminController {

    private final AdminService adminService;
    private final UserService userService;
    private final BookService bookService;
    private final OrderService orderService;
    private final AuditService auditService;
    private final CategoryService categoryService;
    private final AnnouncementService announcementService;
    private final FeedbackService feedbackService;

    @GetMapping("/statistics")
    public Result<Map<String, Object>> statistics() {
        return Result.ok(adminService.statistics());
    }

    // ---------------- 用户管理 ----------------
    @GetMapping("/users")
    public Result<PageResult<UserVO>> users(@RequestParam(defaultValue = "1") int page,
                                            @RequestParam(defaultValue = "10") int size,
                                            @RequestParam(required = false) String keyword) {
        return Result.ok(userService.adminList(page, size, keyword));
    }

    @PutMapping("/users/{id}/status")
    public Result<Void> updateUserStatus(@PathVariable Long id, @Valid @RequestBody UserStatusRequest req,
                                         HttpServletRequest request) {
        userService.updateStatus(CurrentUser.id(), id, req.getStatus());
        auditService.log(CurrentUser.id(), req.getStatus() == 1 ? "USER_ENABLE" : "USER_DISABLE",
                "USER", id, (req.getStatus() == 1 ? "启用" : "禁用") + "用户 #" + id,
                IpUtil.getIp(request));
        return Result.ok();
    }

    // ---------------- 书籍审核 ----------------
    @GetMapping("/books")
    public Result<PageResult<BookVO>> books(@RequestParam(defaultValue = "1") int page,
                                            @RequestParam(defaultValue = "10") int size,
                                            @RequestParam(required = false) String status,
                                            @RequestParam(required = false) String keyword) {
        return Result.ok(bookService.adminList(page, size, status, keyword));
    }

    @PutMapping("/books/{id}/audit")
    public Result<Void> audit(@PathVariable Long id, @Valid @RequestBody AuditRequest req,
                              HttpServletRequest request) {
        bookService.audit(CurrentUser.id(), id, req.getAction(), req.getReason());
        String action = switch (req.getAction()) {
            case "approve" -> "BOOK_APPROVE";
            case "reject" -> "BOOK_REJECT";
            default -> "BOOK_REPUBLISH";
        };
        auditService.log(CurrentUser.id(), action, "BOOK", id,
                ("reject".equals(req.getAction()) ? "驳回原因：" + req.getReason() : "操作成功"),
                IpUtil.getIp(request));
        return Result.ok();
    }

    // ---------------- 订单管理 ----------------
    @GetMapping("/orders")
    public Result<PageResult<OrderVO>> orders(@RequestParam(defaultValue = "1") int page,
                                              @RequestParam(defaultValue = "10") int size,
                                              @RequestParam(required = false) String status,
                                              @RequestParam(required = false) String keyword) {
        return Result.ok(orderService.adminList(status, keyword, page, size));
    }

    @PostMapping("/orders/scan-timeout")
    public Result<Integer> scanTimeout(HttpServletRequest request) {
        int count = orderService.timeoutScan();
        auditService.log(CurrentUser.id(), "ORDER_TIMEOUT_SCAN", "ORDER", null,
                "手动触发超时订单扫描，取消 " + count + " 笔", IpUtil.getIp(request));
        return Result.ok(count);
    }

    // ---------------- 审计日志 ----------------
    @GetMapping("/audit-logs")
    public Result<PageResult<AuditLog>> auditLogs(@RequestParam(defaultValue = "1") int page,
                                                  @RequestParam(defaultValue = "10") int size,
                                                  @RequestParam(required = false) String action) {
        return Result.ok(auditService.page(page, size, action));
    }

    // ---------------- 分类管理 ----------------
    @GetMapping("/categories")
    public Result<List<BookCategory>> categories() {
        return Result.ok(categoryService.all());
    }

    @PostMapping("/categories")
    public Result<Void> saveCategory(@Valid @RequestBody CategoryRequest req, HttpServletRequest request) {
        categoryService.save(req);
        auditService.log(CurrentUser.id(), "CATEGORY_SAVE", "CATEGORY",
                req.getId() == null ? null : req.getId().longValue(),
                "保存分类：" + req.getName(), IpUtil.getIp(request));
        return Result.ok();
    }

    @DeleteMapping("/categories/{id}")
    public Result<Void> deleteCategory(@PathVariable Integer id, HttpServletRequest request) {
        categoryService.delete(id);
        auditService.log(CurrentUser.id(), "CATEGORY_DELETE", "CATEGORY", id.longValue(),
                "删除分类 #" + id, IpUtil.getIp(request));
        return Result.ok();
    }

    // ---------------- 公告管理 ----------------
    @GetMapping("/announcements")
    public Result<List<Announcement>> announcements() {
        return Result.ok(announcementService.adminList());
    }

    @PostMapping("/announcements")
    public Result<Void> createAnnouncement(@Valid @RequestBody AnnouncementRequest req,
                                           HttpServletRequest request) {
        announcementService.save(req);
        auditService.log(CurrentUser.id(), "ANNOUNCEMENT_PUBLISH", "ANNOUNCEMENT", null,
                "发布公告：" + req.getTitle(), IpUtil.getIp(request));
        return Result.ok();
    }

    @PutMapping("/announcements/{id}")
    public Result<Void> updateAnnouncement(@PathVariable Long id, @Valid @RequestBody AnnouncementRequest req,
                                           HttpServletRequest request) {
        announcementService.update(id, req);
        auditService.log(CurrentUser.id(), "ANNOUNCEMENT_UPDATE", "ANNOUNCEMENT", id,
                "更新公告：" + req.getTitle(), IpUtil.getIp(request));
        return Result.ok();
    }

    @DeleteMapping("/announcements/{id}")
    public Result<Void> deleteAnnouncement(@PathVariable Long id, HttpServletRequest request) {
        announcementService.delete(id);
        auditService.log(CurrentUser.id(), "ANNOUNCEMENT_DELETE", "ANNOUNCEMENT", id,
                "删除公告 #" + id, IpUtil.getIp(request));
        return Result.ok();
    }

    // ---------------- 反馈管理 ----------------
    @GetMapping("/feedback")
    public Result<PageResult<Feedback>> feedback(@RequestParam(defaultValue = "1") int page,
                                                 @RequestParam(defaultValue = "10") int size,
                                                 @RequestParam(required = false) String status) {
        return Result.ok(feedbackService.adminList(page, size, status));
    }

    @PutMapping("/feedback/{id}/reply")
    public Result<Void> replyFeedback(@PathVariable Long id, @RequestBody FeedbackReplyRequest req,
                                      HttpServletRequest request) {
        feedbackService.reply(id, req.getReply(), req.getStatus());
        auditService.log(CurrentUser.id(), "FEEDBACK_REPLY", "FEEDBACK", id,
                "回复用户反馈 #" + id, IpUtil.getIp(request));
        return Result.ok();
    }
}
