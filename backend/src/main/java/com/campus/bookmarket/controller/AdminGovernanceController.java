package com.campus.bookmarket.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.campus.bookmarket.common.PageResult;
import com.campus.bookmarket.common.Result;
import com.campus.bookmarket.dto.*;
import com.campus.bookmarket.entity.ContentAppeal;
import com.campus.bookmarket.entity.ContentReport;
import com.campus.bookmarket.entity.ModerationAsset;
import com.campus.bookmarket.entity.Review;
import com.campus.bookmarket.entity.SensitiveWord;
import com.campus.bookmarket.mapper.SensitiveWordMapper;
import com.campus.bookmarket.service.AfterSaleService;
import com.campus.bookmarket.service.AuditService;
import com.campus.bookmarket.service.FileStorageService;
import com.campus.bookmarket.service.ModerationService;
import com.campus.bookmarket.service.ReportService;
import com.campus.bookmarket.service.ReviewService;
import com.campus.bookmarket.util.CurrentUser;
import com.campus.bookmarket.util.IpUtil;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 治理类后台：售后仲裁、内容审核、举报申诉、敏感词维护。
 */
@RestController
@RequestMapping("/api/admin")
@RequiredArgsConstructor
@PreAuthorize("hasRole('ADMIN')")
public class AdminGovernanceController {

    private final AfterSaleService afterSaleService;
    private final ReviewService reviewService;
    private final ReportService reportService;
    private final AuditService auditService;
    private final SensitiveWordMapper sensitiveWordMapper;
    private final ModerationService moderationService;
    private final FileStorageService fileStorageService;

    // ---------------- 售后仲裁 ----------------
    @GetMapping("/after-sales")
    public Result<PageResult<AfterSaleVO>> afterSales(@RequestParam(required = false) String status,
                                                      @RequestParam(required = false) String keyword,
                                                      @RequestParam(defaultValue = "1") int page,
                                                      @RequestParam(defaultValue = "10") int size) {
        return Result.ok(afterSaleService.adminList(status, keyword, page, size));
    }

    @PostMapping("/after-sales/{id}/arbitrate")
    public Result<AfterSaleVO> arbitrate(@PathVariable Long id, @Valid @RequestBody ArbitrateRequest req,
                                         HttpServletRequest request) {
        AfterSaleVO vo = afterSaleService.arbitrate(CurrentUser.id(), id, req);
        auditService.log(CurrentUser.id(), "AFTER_SALE_ARBITRATE", "AFTER_SALE", id,
                "仲裁结论：" + req.getResult(), IpUtil.getIp(request));
        return Result.ok(vo);
    }

    // ---------------- 评价审核 ----------------
    @GetMapping("/reviews")
    public Result<PageResult<Review>> reviews(@RequestParam(required = false) String status,
                                              @RequestParam(defaultValue = "1") int page,
                                              @RequestParam(defaultValue = "10") int size) {
        return Result.ok(reviewService.adminPage(status, page, size));
    }

    @PostMapping("/reviews/{id}/moderate")
    public Result<Void> moderateReview(@PathVariable Long id, @Valid @RequestBody ModerateReviewRequest req,
                                       HttpServletRequest request) {
        reviewService.moderate(CurrentUser.id(), id, req.getAction(), req.getNote());
        auditService.log(CurrentUser.id(), "REVIEW_MODERATE", "REVIEW", id,
                "审核动作：" + req.getAction(), IpUtil.getIp(request));
        return Result.ok();
    }

    // ---------------- 图片审核 ----------------
    @GetMapping("/moderation/assets")
    public Result<PageResult<ModerationAsset>> moderationAssets(
            @RequestParam(defaultValue = "pending") String status,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size) {
        return Result.ok(fileStorageService.adminPage(status, page, size));
    }

    @PostMapping("/moderation/assets/{id}/review")
    public Result<Void> reviewAsset(@PathVariable Long id, @Valid @RequestBody ModerateReviewRequest req,
                                    HttpServletRequest request) {
        fileStorageService.reviewAsset(CurrentUser.id(), id, req.getAction(), req.getNote());
        auditService.log(CurrentUser.id(), "IMAGE_MODERATE", "MODERATION_ASSET", id,
                "审核动作：" + req.getAction(), IpUtil.getIp(request));
        return Result.ok();
    }

    /** 审核图片预览：读取私有目录文件，仅管理员可访问，不暴露公开 URL。 */
    @GetMapping("/moderation/assets/{id}/file")
    public ResponseEntity<byte[]> moderationAssetFile(@PathVariable Long id) {
        FileStorageService.AssetContent content = fileStorageService.readAsset(id);
        MediaType mediaType = content.contentType() == null
                ? MediaType.APPLICATION_OCTET_STREAM
                : MediaType.parseMediaType(content.contentType());
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "inline")
                .header("X-Content-Type-Options", "nosniff")
                .contentType(mediaType)
                .body(content.bytes());
    }

    // ---------------- 举报 / 申诉 ----------------
    @GetMapping("/reports")
    public Result<PageResult<ContentReport>> reports(@RequestParam(required = false) String status,
                                                     @RequestParam(defaultValue = "1") int page,
                                                     @RequestParam(defaultValue = "10") int size) {
        return Result.ok(reportService.adminList(status, page, size));
    }

    @PostMapping("/reports/{id}/handle")
    public Result<Void> handleReport(@PathVariable Long id, @Valid @RequestBody HandleContentRequest req,
                                     HttpServletRequest request) {
        reportService.handleReport(CurrentUser.id(), id, req.getAction(), req.getNote());
        auditService.log(CurrentUser.id(), "REPORT_HANDLE", "REPORT", id,
                "处理结果：" + req.getAction(), IpUtil.getIp(request));
        return Result.ok();
    }

    @GetMapping("/appeals")
    public Result<PageResult<ContentAppeal>> appeals(@RequestParam(required = false) String status,
                                                     @RequestParam(defaultValue = "1") int page,
                                                     @RequestParam(defaultValue = "10") int size) {
        return Result.ok(reportService.adminAppeals(status, page, size));
    }

    @PostMapping("/appeals/{id}/handle")
    public Result<Void> handleAppeal(@PathVariable Long id, @Valid @RequestBody HandleContentRequest req,
                                     HttpServletRequest request) {
        reportService.handleAppeal(CurrentUser.id(), id, req.getAction(), req.getNote());
        auditService.log(CurrentUser.id(), "APPEAL_HANDLE", "APPEAL", id,
                "处理结果：" + req.getAction(), IpUtil.getIp(request));
        return Result.ok();
    }

    // ---------------- 敏感词 ----------------
    @GetMapping("/sensitive-words")
    public Result<List<SensitiveWord>> sensitiveWords() {
        return Result.ok(sensitiveWordMapper.selectList(new LambdaQueryWrapper<SensitiveWord>()
                .orderByDesc(SensitiveWord::getLevel).orderByAsc(SensitiveWord::getId)));
    }

    @PostMapping("/sensitive-words")
    public Result<Void> addSensitiveWord(@Valid @RequestBody SensitiveWordRequest req,
                                         HttpServletRequest request) {
        if (sensitiveWordMapper.selectCount(new LambdaQueryWrapper<SensitiveWord>()
                .eq(SensitiveWord::getWord, req.getWord())) > 0) {
            return Result.error(409, "该敏感词已存在");
        }
        SensitiveWord word = new SensitiveWord();
        word.setWord(req.getWord());
        word.setLevel(req.getLevel());
        word.setCategory(req.getCategory() == null ? "general" : req.getCategory());
        word.setEnabled(1);
        sensitiveWordMapper.insert(word);
        moderationService.refresh();
        auditService.log(CurrentUser.id(), "SENSITIVE_WORD_ADD", "SENSITIVE_WORD", word.getId(),
                "新增敏感词：" + req.getWord(), IpUtil.getIp(request));
        return Result.ok();
    }

    @DeleteMapping("/sensitive-words/{id}")
    public Result<Void> deleteSensitiveWord(@PathVariable Long id, HttpServletRequest request) {
        sensitiveWordMapper.deleteById(id);
        moderationService.refresh();
        auditService.log(CurrentUser.id(), "SENSITIVE_WORD_DELETE", "SENSITIVE_WORD", id,
                "删除敏感词 #" + id, IpUtil.getIp(request));
        return Result.ok();
    }
}
