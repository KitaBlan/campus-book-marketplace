package com.campusbook.controller;

import com.campusbook.common.Result;
import com.campusbook.dto.BookCreateDTO;
import com.campusbook.dto.BookQueryDTO;
import com.campusbook.entity.Book;
import com.campusbook.security.SecurityUtils;
import com.campusbook.service.BookService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/book")
@RequiredArgsConstructor
public class BookController {

    private final BookService bookService;

    @GetMapping("/list")
    public Result<?> searchBooks(BookQueryDTO dto) {
        return Result.success(bookService.searchBooks(dto));
    }

    @GetMapping("/search")
    public Result<?> searchBooksAlias(BookQueryDTO dto) {
        return Result.success(bookService.searchBooks(dto));
    }

    @GetMapping("/{id}")
    public Result<?> getBookById(@PathVariable Long id) {
        return Result.success(bookService.getBookById(id));
    }

    @PostMapping
    public Result<?> createBook(@Valid @RequestBody BookCreateDTO dto) {
        Long userId = SecurityUtils.getCurrentUserId();
        if (SecurityUtils.isAdmin()) {
            return Result.error(403, "管理员不能发布商品，请使用普通用户账号");
        }

        Book book = toBook(dto);
        return Result.success(bookService.createBook(userId, book, dto.getImageUrls()));
    }

    @PutMapping("/{id}")
    public Result<?> updateBook(@PathVariable Long id, @Valid @RequestBody BookCreateDTO dto) {
        Long userId = SecurityUtils.getCurrentUserId();
        return Result.success(bookService.updateBook(id, userId, toBook(dto), dto.getImageUrls()));
    }

    @PutMapping("/{id}/status")
    public Result<?> updateStatus(@PathVariable Long id, @RequestBody Map<String, String> params) {
        Long userId = SecurityUtils.getCurrentUserId();
        String status = params.get("status");
        bookService.updateStatus(id, userId, status);
        return Result.success();
    }

    @DeleteMapping("/{id}")
    public Result<?> deleteBook(@PathVariable Long id) {
        Long userId = SecurityUtils.getCurrentUserId();
        bookService.deleteBook(id, userId);
        return Result.success();
    }

    @GetMapping("/my")
    public Result<?> getMyBooks(@RequestParam(defaultValue = "1") int page,
                                 @RequestParam(defaultValue = "10") int pageSize) {
        Long userId = SecurityUtils.getCurrentUserId();
        return Result.success(bookService.getMyBooks(userId, page, pageSize));
    }

    private String normalizeBlank(String value) {
        if (value == null || value.trim().isEmpty()) {
            return null;
        }
        return value.trim();
    }

    private String resolveCoverImage(BookCreateDTO dto) {
        String coverImage = normalizeBlank(dto.getCoverImage());
        if (coverImage != null) {
            return coverImage;
        }
        if (dto.getImageUrls() != null && !dto.getImageUrls().isEmpty()) {
            return normalizeBlank(dto.getImageUrls().get(0));
        }
        return null;
    }

    private Book toBook(BookCreateDTO dto) {
        Book book = new Book();
        book.setTitle(dto.getTitle().trim());
        book.setAuthor(dto.getAuthor().trim());
        book.setIsbn(normalizeBlank(dto.getIsbn()));
        book.setOriginalPrice(dto.getOriginalPrice());
        book.setPrice(dto.getPrice());
        book.setConditionLevel(dto.getConditionLevel());
        book.setCategoryId(dto.getCategoryId());
        book.setCoverImage(resolveCoverImage(dto));
        book.setDescription(normalizeBlank(dto.getDescription()));
        return book;
    }

}
