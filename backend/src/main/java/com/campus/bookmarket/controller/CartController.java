package com.campus.bookmarket.controller;

import com.campus.bookmarket.common.Result;
import com.campus.bookmarket.service.CartService;
import com.campus.bookmarket.util.CurrentUser;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/cart")
@RequiredArgsConstructor
public class CartController {

    private final CartService cartService;

    @GetMapping
    public Result<List<Map<String, Object>>> list() {
        return Result.ok(cartService.list(CurrentUser.id()));
    }

    @PostMapping
    public Result<Void> add(@RequestBody Map<String, Long> body) {
        Long bookId = body.get("bookId");
        cartService.add(CurrentUser.id(), bookId);
        return Result.ok();
    }

    @DeleteMapping("/{bookId}")
    public Result<Void> remove(@PathVariable Long bookId) {
        cartService.remove(CurrentUser.id(), bookId);
        return Result.ok();
    }

    @PutMapping("/{bookId}/selected")
    public Result<Void> selected(@PathVariable Long bookId, @RequestParam boolean selected) {
        cartService.updateSelected(CurrentUser.id(), bookId, selected);
        return Result.ok();
    }

    @GetMapping("/count")
    public Result<Long> count() {
        return Result.ok(cartService.count(CurrentUser.id()));
    }
}
