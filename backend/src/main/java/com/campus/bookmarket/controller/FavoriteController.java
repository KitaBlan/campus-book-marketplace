package com.campus.bookmarket.controller;

import com.campus.bookmarket.common.Result;
import com.campus.bookmarket.dto.BookVO;
import com.campus.bookmarket.service.FavoriteService;
import com.campus.bookmarket.util.CurrentUser;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/favorites")
@RequiredArgsConstructor
public class FavoriteController {

    private final FavoriteService favoriteService;

    @GetMapping
    public Result<List<BookVO>> list() {
        return Result.ok(favoriteService.list(CurrentUser.id()));
    }

    @PostMapping("/{bookId}")
    public Result<Boolean> toggle(@PathVariable Long bookId) {
        return Result.ok(favoriteService.toggle(CurrentUser.id(), bookId));
    }

    @GetMapping("/{bookId}/status")
    public Result<Boolean> status(@PathVariable Long bookId) {
        return Result.ok(favoriteService.isFavorited(CurrentUser.id(), bookId));
    }
}
