package com.campus.bookmarket.controller;

import com.campus.bookmarket.common.Result;
import com.campus.bookmarket.dto.RealNameRequest;
import com.campus.bookmarket.dto.SmsSendRequest;
import com.campus.bookmarket.service.VerificationService;
import com.campus.bookmarket.util.CurrentUser;
import com.campus.bookmarket.util.IpUtil;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/verification")
@RequiredArgsConstructor
public class VerificationController {

    private final VerificationService verificationService;

    /** 注册/登录前也需要发码，因此匿名可访问，靠手机号+IP 频控防刷 */
    @PostMapping("/sms")
    public Result<Void> sendSms(@Valid @RequestBody SmsSendRequest req, HttpServletRequest request) {
        verificationService.sendSms(req.getPhone(), req.getScene(), IpUtil.getIp(request));
        return Result.ok();
    }

    @PostMapping("/real-name")
    public Result<Map<String, Object>> realName(@Valid @RequestBody RealNameRequest req) {
        return Result.ok(verificationService.submitRealName(CurrentUser.id(), req));
    }

    @GetMapping("/status")
    public Result<Map<String, Object>> status() {
        return Result.ok(verificationService.status(CurrentUser.id()));
    }
}
