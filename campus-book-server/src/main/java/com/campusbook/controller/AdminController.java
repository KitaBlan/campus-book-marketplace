package com.campusbook.controller;

import com.campusbook.common.Result;
import com.campusbook.entity.Announcement;
import com.campusbook.entity.BookCategory;
import com.campusbook.service.AdminService;
import com.campusbook.service.AuditLogService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@Tag(name = "管理后台", description = "管理员专用接口")
@RestController
@RequestMapping("/api/admin")
@RequiredArgsConstructor
@PreAuthorize("hasRole('ADMIN')")
public class AdminController {

    private final AdminService adminService;
    private final AuditLogService auditLogService;

    // User management
    @Operation(summary = "获取用户列表")
    @GetMapping("/users")
    public Result<?> getUsers(@RequestParam(defaultValue = "1") int page,
                              @RequestParam(defaultValue = "10") int pageSize,
                              @RequestParam(required = false) String keyword) {
        return Result.success(adminService.getUsers(page, pageSize, keyword));
    }

    @Operation(summary = "启用/禁用用户")
    @PutMapping("/users/{id}/status")
    public Result<?> updateUserStatus(@PathVariable Long id, @RequestBody Map<String, Integer> params) {
        Integer status = params.get("status");
        if (status == null || (status != 0 && status != 1)) {
            return Result.error(400, "状态值无效（0或1）");
        }
        adminService.updateUserStatus(id, status);
        return Result.success();
    }

    // Book audit
    @Operation(summary = "获取待审核书籍")
    @GetMapping("/books/pending")
    public Result<?> getPendingBooks(@RequestParam(defaultValue = "1") int page,
                                     @RequestParam(defaultValue = "10") int pageSize) {
        return Result.success(adminService.getPendingBooks(page, pageSize));
    }

    @Operation(summary = "获取已审核书籍")
    @GetMapping("/books/reviewed")
    public Result<?> getReviewedBooks(@RequestParam(defaultValue = "1") int page,
                                      @RequestParam(defaultValue = "10") int pageSize) {
        return Result.success(adminService.getReviewedBooks(page, pageSize));
    }

    @Operation(summary = "审核书籍")
    @PutMapping("/books/{id}/audit")
    public Result<?> auditBook(@PathVariable Long id, @RequestBody Map<String, String> params) {
        String status = params.get("status");
        String reason = params.getOrDefault("reason", "");
        adminService.auditBook(id, status, reason);
        return Result.success();
    }

    @Operation(summary = "管理员删除书籍")
    @DeleteMapping("/books/{id}")
    public Result<?> deleteBook(@PathVariable Long id) {
        adminService.deleteBook(id);
        return Result.success();
    }

    @Operation(summary = "管理员删除评价")
    @DeleteMapping("/reviews/{id}")
    public Result<?> deleteReview(@PathVariable Long id) {
        adminService.deleteReview(id);
        return Result.success();
    }

    // Order management
    @Operation(summary = "获取全部订单")
    @GetMapping("/orders")
    public Result<?> getOrders(@RequestParam(defaultValue = "1") int page,
                               @RequestParam(defaultValue = "15") int pageSize,
                               @RequestParam(required = false) String keyword,
                               @RequestParam(required = false) String status) {
        return Result.success(adminService.getAllOrders(page, pageSize, keyword, status));
    }

    // Statistics
    @Operation(summary = "获取统计数据")
    @GetMapping("/statistics")
    public Result<?> getStatistics() {
        return Result.success(adminService.getStatistics());
    }

    // Category CRUD
    @Operation(summary = "获取分类列表")
    @GetMapping("/categories")
    public Result<?> getCategories() {
        return Result.success(adminService.getCategories());
    }

    @Operation(summary = "创建分类")
    @PostMapping("/categories")
    public Result<?> createCategory(@RequestBody BookCategory category) {
        return Result.success(adminService.createCategory(category));
    }

    @Operation(summary = "修改分类")
    @PutMapping("/categories/{id}")
    public Result<?> updateCategory(@PathVariable Integer id, @RequestBody BookCategory category) {
        return Result.success(adminService.updateCategory(id, category));
    }

    @Operation(summary = "删除分类")
    @DeleteMapping("/categories/{id}")
    public Result<?> deleteCategory(@PathVariable Integer id) {
        adminService.deleteCategory(id);
        return Result.success();
    }

    // Announcement CRUD
    @Operation(summary = "获取公告列表")
    @GetMapping("/announcements")
    public Result<?> getAnnouncements() {
        return Result.success(adminService.getAnnouncements());
    }

    @Operation(summary = "发布公告")
    @PostMapping("/announcements")
    public Result<?> createAnnouncement(@RequestBody Announcement announcement) {
        return Result.success(adminService.createAnnouncement(announcement));
    }

    @Operation(summary = "修改公告")
    @PutMapping("/announcements/{id}")
    public Result<?> updateAnnouncement(@PathVariable Long id, @RequestBody Announcement announcement) {
        return Result.success(adminService.updateAnnouncement(id, announcement));
    }

    @Operation(summary = "删除公告")
    @DeleteMapping("/announcements/{id}")
    public Result<?> deleteAnnouncement(@PathVariable Long id) {
        adminService.deleteAnnouncement(id);
        return Result.success();
    }

    // Audit log
    @Operation(summary = "获取操作日志")
    @GetMapping("/logs")
    public Result<?> getLogs(@RequestParam(defaultValue = "1") int page,
                             @RequestParam(defaultValue = "20") int pageSize,
                             @RequestParam(required = false) String action,
                             @RequestParam(required = false) String targetType) {
        return Result.success(auditLogService.getLogs(page, pageSize, action, targetType));
    }
}
