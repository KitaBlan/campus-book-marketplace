package com.campusbook.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.campusbook.dto.BookQueryDTO;
import com.campusbook.entity.Book;
import com.campusbook.vo.BookVO;

import java.util.List;

public interface BookService {
    Book createBook(Long userId, Book book, List<String> imageUrls);
    Book updateBook(Long bookId, Long userId, Book book, List<String> imageUrls);
    BookVO getBookById(Long id);
    IPage<BookVO> searchBooks(BookQueryDTO dto);
    void updateStatus(Long bookId, Long userId, String status);
    void deleteBook(Long bookId, Long userId);
    IPage<Book> getMyBooks(Long userId, int page, int pageSize);
}
