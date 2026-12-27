package com.campus.bookmarket.controller;

import com.campus.bookmarket.common.Result;
import com.campus.bookmarket.dto.ConsentRequest;
import com.campus.bookmarket.dto.DeleteAccountRequest;
import com.campus.bookmarket.entity.PrivacyRequest;
import com.campus.bookmarket.entity.UserConsent;
import com.campus.bookmarket.service.PrivacyService;
import com.campus.bookmarket.util.CurrentUser;
import com.campus.bookmarket.util.IpUtil;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/privacy")
@RequiredArgsConstructor
public class PrivacyController {

    private final PrivacyService privacyService;

    @PostMapping("/consents")
    public Result<Void> consent(@Valid @RequestBody ConsentRequest req, HttpServletRequest request) {
        privacyService.recordConsent(CurrentUser.id(), req, IpUtil.getIp(request),
                request.getHeader("User-Agent"));
        return Result.ok();
    }

    @GetMapping("/consents")
    public Result<List<UserConsent>> consents() {
        return Result.ok(privacyService.consents(CurrentUser.id()));
    }

    @GetMapping("/consent-status")
    public Result<Map<String, Object>> consentStatus() {
        return Result.ok(privacyService.consentStatus(CurrentUser.id()));
    }

    /** 创建异步导出任务，返回任务状态；生成后有效期内可下载。 */
    @PostMapping("/export")
    public Result<Map<String, Object>> createExport() {
        return Result.ok(privacyService.createExport(CurrentUser.id()));
    }

    @GetMapping("/export/{id}")
    public Result<Map<String, Object>> exportStatus(@PathVariable Long id) {
        return Result.ok(privacyService.exportStatus(CurrentUser.id(), id));
    }

    @GetMapping("/export/{id}/download")
    public ResponseEntity<String> download(@PathVariable Long id) {
        String payload = privacyService.downloadExport(CurrentUser.id(), id);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=\"personal-data-" + id + ".json\"")
                .contentType(new MediaType(MediaType.APPLICATION_JSON, StandardCharsets.UTF_8))
                .body(payload);
    }

    @PostMapping("/delete")
    public Result<Void> delete(@Valid @RequestBody DeleteAccountRequest req, HttpServletRequest request) {
        privacyService.deleteAccount(CurrentUser.id(), req, IpUtil.getIp(request));
        return Result.ok();
    }

    @GetMapping("/requests")
    public Result<List<PrivacyRequest>> requests() {
        return Result.ok(privacyService.requests(CurrentUser.id()));
    }
}
