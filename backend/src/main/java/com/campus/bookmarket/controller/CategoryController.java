package com.campus.bookmarket.controller;

import com.campus.bookmarket.common.Result;
import com.campus.bookmarket.entity.BookCategory;
import com.campus.bookmarket.service.CategoryService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/categories")
@RequiredArgsConstructor
public class CategoryController {

    private final CategoryService categoryService;

    @GetMapping
    public Result<List<Map<String, Object>>> tree() {
        return Result.ok(categoryService.tree());
    }

    @GetMapping("/all")
    public Result<List<BookCategory>> all() {
        return Result.ok(categoryService.all());
    }
}
