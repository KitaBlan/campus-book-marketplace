package com.campus.bookmarket.controller;

import com.campus.bookmarket.common.PageResult;
import com.campus.bookmarket.common.Result;
import com.campus.bookmarket.dto.BookRequest;
import com.campus.bookmarket.dto.BookVO;
import com.campus.bookmarket.service.BookService;
import com.campus.bookmarket.util.CurrentUser;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.List;

@RestController
@RequestMapping("/api/book")
@RequiredArgsConstructor
public class BookController {

    private final BookService bookService;

    @GetMapping("/list")
    public Result<PageResult<BookVO>> list(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String isbn,
            @RequestParam(required = false) String major,
            @RequestParam(required = false) String course,
            @RequestParam(required = false) Integer categoryId,
            @RequestParam(required = false) BigDecimal minPrice,
            @RequestParam(required = false) BigDecimal maxPrice,
            @RequestParam(required = false) Integer conditionLevel,
            @RequestParam(defaultValue = "latest") String sort,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "12") int size) {
        Long viewer = CurrentUser.isAdmin() || isLogged() ? CurrentUser.id() : null;
        return Result.ok(bookService.search(keyword, isbn, major, course, categoryId,
                minPrice, maxPrice, conditionLevel, sort, page, Math.min(size, 50), viewer));
    }

    @GetMapping("/hot")
    public Result<List<BookVO>> hot(@RequestParam(defaultValue = "8") int limit) {
        return Result.ok(bookService.hot(limit));
    }

    @GetMapping("/my")
    public Result<PageResult<BookVO>> my(@RequestParam(required = false) String status,
                                         @RequestParam(defaultValue = "1") int page,
                                         @RequestParam(defaultValue = "10") int size) {
        return Result.ok(bookService.myBooks(CurrentUser.id(), page, size, status));
    }

    @GetMapping("/{id:[0-9]+}")
    public Result<BookVO> detail(@PathVariable Long id) {
        Long viewer = isLogged() ? CurrentUser.id() : null;
        return Result.ok(bookService.detail(id, viewer));
    }

    @PostMapping
    public Result<Long> publish(@Valid @RequestBody BookRequest req) {
        return Result.ok(bookService.publish(CurrentUser.id(), req));
    }

    @PutMapping("/{id}")
    public Result<Void> update(@PathVariable Long id, @Valid @RequestBody BookRequest req) {
        bookService.update(CurrentUser.id(), id, req);
        return Result.ok();
    }

    @PutMapping("/{id}/off-shelf")
    public Result<Void> offShelf(@PathVariable Long id) {
        bookService.offShelf(CurrentUser.id(), id);
        return Result.ok();
    }

    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        bookService.delete(CurrentUser.id(), id);
        return Result.ok();
    }

    private boolean isLogged() {
        try {
            CurrentUser.get();
            return true;
        } catch (Exception e) {
            return false;
        }
    }
}
