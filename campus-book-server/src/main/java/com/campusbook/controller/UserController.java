package com.campusbook.controller;

import com.campusbook.common.Result;
import com.campusbook.dto.LoginDTO;
import com.campusbook.dto.RegisterDTO;
import com.campusbook.entity.User;
import com.campusbook.security.SecurityUtils;
import com.campusbook.service.UserService;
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
    public Result<?> register(@Valid @RequestBody RegisterDTO dto) {
        return Result.success(userService.register(dto));
    }

    @PostMapping("/login")
    public Result<?> login(@Valid @RequestBody LoginDTO dto) {
        Map<String, Object> result = userService.login(dto);
        return Result.success(result);
    }

    @GetMapping("/profile")
    public Result<?> getProfile() {
        Long userId = SecurityUtils.getCurrentUserId();
        return Result.success(userService.getProfile(userId));
    }

    @PutMapping("/profile")
    public Result<?> updateProfile(@RequestBody User updateData) {
        Long userId = SecurityUtils.getCurrentUserId();
        return Result.success(userService.updateProfile(userId, updateData));
    }

    @PutMapping("/password")
    public Result<?> changePassword(@RequestBody Map<String, String> params) {
        Long userId = SecurityUtils.getCurrentUserId();
        String oldPwd = params.get("oldPassword");
        String newPwd = params.get("newPassword");
        if (oldPwd == null || oldPwd.isEmpty()) {
            return Result.error(400, "原密码不能为空");
        }
        if (newPwd == null || newPwd.isEmpty()) {
            return Result.error(400, "新密码不能为空");
        }
        userService.changePassword(userId, oldPwd, newPwd);
        return Result.success();
    }

}
