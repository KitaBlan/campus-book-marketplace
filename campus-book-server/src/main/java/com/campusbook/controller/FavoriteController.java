package com.campusbook.controller;

import com.campusbook.common.Result;
import com.campusbook.security.SecurityUtils;
import com.campusbook.service.FavoriteService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/favorite")
@RequiredArgsConstructor
public class FavoriteController {

    private final FavoriteService favoriteService;

    @PostMapping("/{bookId}")
    public Result<?> addFavorite(@PathVariable Long bookId) {
        if (SecurityUtils.isAdmin()) {
            return Result.error(403, "管理员不能收藏商品，请使用普通用户账号");
        }
        Long userId = SecurityUtils.getCurrentUserId();
        favoriteService.addFavorite(userId, bookId);
        return Result.success();
    }

    @DeleteMapping("/{bookId}")
    public Result<?> removeFavorite(@PathVariable Long bookId) {
        Long userId = SecurityUtils.getCurrentUserId();
        favoriteService.removeFavorite(userId, bookId);
        return Result.success();
    }

    @GetMapping("/check/{bookId}")
    public Result<?> checkFavorite(@PathVariable Long bookId) {
        Long userId = SecurityUtils.getCurrentUserId();
        return Result.success(favoriteService.isFavorited(userId, bookId));
    }

    @GetMapping("/list")
    public Result<?> getUserFavorites(@RequestParam(defaultValue = "1") int page,
                                       @RequestParam(defaultValue = "10") int pageSize) {
        Long userId = SecurityUtils.getCurrentUserId();
        return Result.success(favoriteService.getUserFavorites(userId, page, pageSize));
    }

}
