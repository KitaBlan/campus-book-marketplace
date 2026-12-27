package com.campus.bookmarket.controller;

import com.campus.bookmarket.common.Result;
import com.campus.bookmarket.dto.*;
import com.campus.bookmarket.service.UserService;
import com.campus.bookmarket.util.CurrentUser;
import com.campus.bookmarket.util.IpUtil;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/user")
@RequiredArgsConstructor
public class UserController {

    private final UserService userService;

    @PostMapping("/register")
    public Result<LoginResponse> register(@Valid @RequestBody RegisterRequest req, HttpServletRequest request) {
        return Result.ok(userService.register(req, IpUtil.getIp(request)));
    }

    @PostMapping("/login")
    public Result<LoginResponse> login(@Valid @RequestBody LoginRequest req, HttpServletRequest request) {
        return Result.ok(userService.login(req, IpUtil.getIp(request)));
    }

    @GetMapping("/me")
    public Result<UserVO> me() {
        return Result.ok(userService.me(CurrentUser.id()));
    }

    @PutMapping("/profile")
    public Result<Void> updateProfile(@Valid @RequestBody ProfileUpdateRequest req, HttpServletRequest request) {
        userService.updateProfile(CurrentUser.id(), req, IpUtil.getIp(request));
        return Result.ok();
    }

    @PostMapping("/logout")
    public Result<Void> logout() {
        userService.logout(CurrentUser.id());
        return Result.ok();
    }

    @PutMapping("/password")
    public Result<LoginResponse> changePassword(@Valid @RequestBody PasswordChangeRequest req) {
        return Result.ok(userService.changePassword(CurrentUser.id(), req));
    }

    @GetMapping("/stats")
    public Result<Map<String, Object>> stats() {
        return Result.ok(userService.stats(CurrentUser.id()));
    }

    @GetMapping("/{id:[0-9]+}")
    public Result<UserVO> publicProfile(@PathVariable Long id) {
        return Result.ok(userService.publicProfile(id));
    }
}
