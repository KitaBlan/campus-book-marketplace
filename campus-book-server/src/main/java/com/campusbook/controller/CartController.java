package com.campusbook.controller;

import com.campusbook.common.Result;
import com.campusbook.security.SecurityUtils;
import com.campusbook.service.CartService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/cart")
@RequiredArgsConstructor
public class CartController {

    private final CartService cartService;

    @GetMapping
    public Result<?> getCart() {
        Long userId = SecurityUtils.getCurrentUserId();
        return Result.success(cartService.getCart(userId));
    }

    @PostMapping("/{bookId}")
    public Result<?> addToCart(@PathVariable Long bookId) {
        if (SecurityUtils.isAdmin()) {
            return Result.error(403, "管理员不能使用购物车功能");
        }
        Long userId = SecurityUtils.getCurrentUserId();
        cartService.addToCart(userId, bookId);
        return Result.success();
    }

    @DeleteMapping("/{bookId}")
    public Result<?> removeFromCart(@PathVariable Long bookId) {
        Long userId = SecurityUtils.getCurrentUserId();
        cartService.removeFromCart(userId, bookId);
        return Result.success();
    }

    @DeleteMapping("/clear")
    public Result<?> clearCart() {
        Long userId = SecurityUtils.getCurrentUserId();
        cartService.clearCart(userId);
        return Result.success();
    }

}
