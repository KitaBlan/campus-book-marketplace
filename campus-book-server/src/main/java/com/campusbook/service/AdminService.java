package com.campusbook.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.campusbook.entity.Announcement;
import com.campusbook.entity.Book;
import com.campusbook.entity.BookCategory;
import com.campusbook.entity.User;

import com.campusbook.vo.BookVO;
import com.campusbook.vo.OrderVO;

import java.util.List;
import java.util.Map;

public interface AdminService {
    IPage<User> getUsers(int page, int pageSize, String keyword);
    void updateUserStatus(Long userId, Integer status);
    IPage<BookVO> getPendingBooks(int page, int pageSize);
    IPage<BookVO> getReviewedBooks(int page, int pageSize);
    void auditBook(Long bookId, String status, String reason);
    void deleteBook(Long bookId);
    void deleteReview(Long reviewId);
    Map<String, Object> getStatistics();
    IPage<OrderVO> getAllOrders(int page, int pageSize, String keyword, String status);
    List<BookCategory> getCategories();
    BookCategory createCategory(BookCategory category);
    BookCategory updateCategory(Integer id, BookCategory category);
    void deleteCategory(Integer id);
    List<Announcement> getAnnouncements();
    Announcement createAnnouncement(Announcement announcement);
    Announcement updateAnnouncement(Long id, Announcement announcement);
    void deleteAnnouncement(Long id);
}
