package com.campusbook.controller;

import com.campusbook.common.Result;
import com.campusbook.service.AdminService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/categories")
@RequiredArgsConstructor
public class CategoryController {

    private final AdminService adminService;

    @GetMapping
    public Result<?> getCategories() {
        return Result.success(adminService.getCategories());
    }
}
