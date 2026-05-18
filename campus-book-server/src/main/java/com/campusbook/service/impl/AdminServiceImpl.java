package com.campusbook.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campusbook.common.BusinessException;
import com.campusbook.entity.*;
import com.campusbook.mapper.*;
import com.campusbook.service.AdminService;
import com.campusbook.service.AuditLogService;
import com.campusbook.service.NotificationService;
import com.campusbook.vo.BookVO;
import com.campusbook.vo.OrderVO;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class AdminServiceImpl implements AdminService {

    private final UserMapper userMapper;
    private final BookMapper bookMapper;
    private final OrderMapper orderMapper;
    private final BookCategoryMapper bookCategoryMapper;
    private final BookImageMapper bookImageMapper;
    private final AnnouncementMapper announcementMapper;
    private final ReviewMapper reviewMapper;
    private final NotificationService notificationService;
    private final AuditLogService auditLogService;
    private final HttpServletRequest request;

    private void audit(String action, String targetType, Long targetId, String detail) {
        String ip = request.getHeader("X-Forwarded-For");
        if (ip != null && !ip.isEmpty()) {
            int comma = ip.indexOf(',');
            if (comma > 0) ip = ip.substring(0, comma).trim();
        } else {
            ip = request.getRemoteAddr();
        }
        auditLogService.log(getOperatorId(), action, targetType, targetId, detail, ip);
    }

    private Long getOperatorId() {
        return com.campusbook.security.SecurityUtils.getCurrentUserId();
    }

    private BookVO toBookVO(Book book) {
        BookVO vo = new BookVO();
        org.springframework.beans.BeanUtils.copyProperties(book, vo);

        User seller = userMapper.selectById(book.getUserId());
        if (seller != null) {
            vo.setSellerName(seller.getNickname());
            vo.setSellerAvatar(seller.getAvatar());
            vo.setSellerCreditScore(seller.getCreditScore());
        }

        BookCategory category = bookCategoryMapper.selectById(book.getCategoryId());
        if (category != null) {
            vo.setCategoryName(category.getName());
        }

        List<BookImage> images = bookImageMapper.findByBookId(book.getId());
        vo.setImageUrls(images.stream().map(BookImage::getImageUrl).collect(java.util.stream.Collectors.toList()));

        return vo;
    }

    @Override
    public IPage<User> getUsers(int page, int pageSize, String keyword) {
        Page<User> pageObj = new Page<>(page, pageSize);
        LambdaQueryWrapper<User> wrapper = new LambdaQueryWrapper<User>();

        if (keyword != null && !keyword.isEmpty()) {
            wrapper.like(User::getUsername, keyword)
                    .or()
                    .like(User::getNickname, keyword)
                    .or()
                    .like(User::getPhone, keyword);
        }

        wrapper.orderByDesc(User::getCreateTime);
        return userMapper.selectPage(pageObj, wrapper);
    }

    @Override
    @Transactional
    public void updateUserStatus(Long userId, Integer status) {
        User user = userMapper.selectById(userId);
        if (user == null) {
            throw new BusinessException(404, "用户不存在");
        }
        Long operatorId = getOperatorId();
        if (user.getId().equals(operatorId)) {
            throw new BusinessException(400, "不能禁用自己的账号");
        }
        user.setStatus(status);
        userMapper.updateById(user);
        audit(status == 1 ? "enable_user" : "disable_user", "user", userId,
                "用户 " + user.getUsername() + " 已被" + (status == 1 ? "启用" : "禁用"));
    }

    @Override
    public IPage<BookVO> getPendingBooks(int page, int pageSize) {
        Page<Book> pageObj = new Page<>(page, pageSize);
        LambdaQueryWrapper<Book> wrapper = new LambdaQueryWrapper<Book>()
                .eq(Book::getStatus, "pending")
                .orderByDesc(Book::getCreateTime);
        IPage<Book> result = bookMapper.selectPage(pageObj, wrapper);
        return result.convert(this::toBookVO);
    }

    @Override
    public IPage<BookVO> getReviewedBooks(int page, int pageSize) {
        Page<Book> pageObj = new Page<>(page, pageSize);
        LambdaQueryWrapper<Book> wrapper = new LambdaQueryWrapper<Book>()
                .ne(Book::getStatus, "pending")
                .orderByDesc(Book::getCreateTime);
        IPage<Book> result = bookMapper.selectPage(pageObj, wrapper);
        return result.convert(this::toBookVO);
    }

    @Override
    @Transactional
    public void auditBook(Long bookId, String status, String reason) {
        Book book = bookMapper.selectById(bookId);
        if (book == null) {
            throw new BusinessException(404, "书籍不存在");
        }
        if (!"pending".equals(book.getStatus())) {
            throw new BusinessException(400, "该书籍已审核过");
        }
        if (!"approved".equals(status) && !"rejected".equals(status)) {
            throw new BusinessException(400, "审核状态无效");
        }
        book.setStatus(status);
        if ("rejected".equals(status) && reason != null && !reason.isEmpty()) {
            book.setRejectReason(reason);
        }
        bookMapper.updateById(book);
        String safeTitle = book.getTitle() != null ? book.getTitle() : "未知书籍";
        if ("approved".equals(status)) {
            notificationService.createNotification(book.getUserId(), "review",
                    "书籍审核通过", "您的书籍《" + safeTitle + "》已通过审核并上架", book.getId());
            audit("approve_book", "book", bookId, "审核通过：《" + safeTitle + "》");
        } else {
            String rejectMsg = (reason != null && !reason.isEmpty()) ? "，原因：" + reason : "";
            notificationService.createNotification(book.getUserId(), "review",
                    "书籍审核未通过", "您的书籍《" + safeTitle + "》未通过审核" + rejectMsg, book.getId());
            audit("reject_book", "book", bookId, "审核驳回：《" + safeTitle + "》" + rejectMsg);
        }
    }

    @Override
    @Transactional
    public void deleteBook(Long bookId) {
        Book book = bookMapper.selectById(bookId);
        if (book == null) {
            throw new BusinessException(404, "书籍不存在");
        }
        bookMapper.deleteById(bookId);
        bookImageMapper.delete(new LambdaQueryWrapper<BookImage>().eq(BookImage::getBookId, bookId));
        audit("delete_book", "book", bookId, "删除书籍：《" + (book.getTitle() != null ? book.getTitle() : "未知") + "》");
    }

    @Override
    @Transactional
    public void deleteReview(Long reviewId) {
        Review review = reviewMapper.selectById(reviewId);
        if (review == null) {
            throw new BusinessException(404, "评价不存在");
        }
        reviewMapper.deleteById(reviewId);
        audit("delete_review", "review", reviewId, "删除评价 ID:" + reviewId);
    }

    @Override
    public IPage<OrderVO> getAllOrders(int page, int pageSize, String keyword, String status) {
        Page<OrderVO> pageObj = new Page<>(page, pageSize);
        return orderMapper.selectOrderVOPage(pageObj, keyword, status);
    }

    @Override
    public Map<String, Object> getStatistics() {
        Map<String, Object> stats = new HashMap<>();

        Long userCount = userMapper.selectCount(
                new LambdaQueryWrapper<User>().eq(User::getRole, "USER"));
        stats.put("userCount", userCount);

        Long bookCount = bookMapper.selectCount(null);
        stats.put("bookCount", bookCount);

        Long orderCount = orderMapper.selectCount(null);
        stats.put("orderCount", orderCount);

        LocalDateTime todayStart = LocalDateTime.of(LocalDate.now(), LocalTime.MIN);
        LocalDateTime todayEnd = LocalDateTime.of(LocalDate.now(), LocalTime.MAX);
        Long todayOrderCount = orderMapper.selectCount(
                new LambdaQueryWrapper<Order>()
                        .ge(Order::getCreateTime, todayStart)
                        .le(Order::getCreateTime, todayEnd));
        stats.put("todayOrderCount", todayOrderCount);

        List<Order> completedOrders = orderMapper.selectList(
                new LambdaQueryWrapper<Order>().eq(Order::getStatus, "completed"));
        BigDecimal totalAmount = completedOrders.stream()
                .map(Order::getAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        stats.put("totalAmount", totalAmount);

        Long pendingBooks = bookMapper.selectCount(
                new LambdaQueryWrapper<Book>().eq(Book::getStatus, "pending"));
        stats.put("pendingBooks", pendingBooks);

        List<Map<String, Object>> dailyOrders = new java.util.ArrayList<>();
        for (int i = 6; i >= 0; i--) {
            LocalDate date = LocalDate.now().minusDays(i);
            LocalDateTime dayStart = LocalDateTime.of(date, LocalTime.MIN);
            LocalDateTime dayEnd = LocalDateTime.of(date, LocalTime.MAX);
            Long count = orderMapper.selectCount(
                    new LambdaQueryWrapper<Order>()
                            .ge(Order::getCreateTime, dayStart)
                            .le(Order::getCreateTime, dayEnd));
            Map<String, Object> item = new HashMap<>();
            item.put("date", date.toString());
            item.put("count", count);
            dailyOrders.add(item);
        }
        stats.put("dailyOrders", dailyOrders);

        List<Map<String, Object>> categoryDistribution = new java.util.ArrayList<>();
        List<BookCategory> categories = bookCategoryMapper.selectList(null);
        for (BookCategory cat : categories) {
            Long cnt = bookMapper.selectCount(
                    new LambdaQueryWrapper<Book>().eq(Book::getCategoryId, cat.getId()));
            if (cnt > 0) {
                Map<String, Object> item = new HashMap<>();
                item.put("name", cat.getName());
                item.put("value", cnt);
                categoryDistribution.add(item);
            }
        }
        stats.put("categoryDistribution", categoryDistribution);

        return stats;
    }

    @Override
    public List<BookCategory> getCategories() {
        return bookCategoryMapper.selectList(
                new LambdaQueryWrapper<BookCategory>().orderByAsc(BookCategory::getSortOrder));
    }

    @Override
    @Transactional
    public BookCategory createCategory(BookCategory category) {
        bookCategoryMapper.insert(category);
        audit("create_category", "category", category.getId().longValue(),
                "创建分类：" + category.getName());
        return category;
    }

    @Override
    @Transactional
    public BookCategory updateCategory(Integer id, BookCategory category) {
        BookCategory existing = bookCategoryMapper.selectById(id);
        if (existing == null) {
            throw new BusinessException(404, "分类不存在");
        }
        category.setId(id);
        bookCategoryMapper.updateById(category);
        audit("update_category", "category", id.longValue(),
                "修改分类：" + category.getName());
        return bookCategoryMapper.selectById(id);
    }

    @Override
    @Transactional
    public void deleteCategory(Integer id) {
        BookCategory existing = bookCategoryMapper.selectById(id);
        if (existing == null) {
            throw new BusinessException(404, "分类不存在");
        }
        bookCategoryMapper.deleteById(id);
        audit("delete_category", "category", id.longValue(),
                "删除分类：" + existing.getName());
    }

    @Override
    public List<Announcement> getAnnouncements() {
        return announcementMapper.selectList(
                new LambdaQueryWrapper<Announcement>()
                        .orderByDesc(Announcement::getCreateTime));
    }

    @Override
    @Transactional
    public Announcement createAnnouncement(Announcement announcement) {
        if (announcement.getStatus() == null) {
            announcement.setStatus(1);
        }
        announcementMapper.insert(announcement);
        audit("create_announcement", "announcement", announcement.getId(),
                "发布公告：《" + announcement.getTitle() + "》");
        return announcement;
    }

    @Override
    @Transactional
    public Announcement updateAnnouncement(Long id, Announcement announcement) {
        Announcement existing = announcementMapper.selectById(id);
        if (existing == null) {
            throw new BusinessException(404, "公告不存在");
        }
        announcement.setId(id);
        announcementMapper.updateById(announcement);
        audit("update_announcement", "announcement", id,
                "修改公告：《" + announcement.getTitle() + "》");
        return announcementMapper.selectById(id);
    }

    @Override
    @Transactional
    public void deleteAnnouncement(Long id) {
        Announcement existing = announcementMapper.selectById(id);
        if (existing == null) {
            throw new BusinessException(404, "公告不存在");
        }
        announcementMapper.deleteById(id);
        audit("delete_announcement", "announcement", id,
                "删除公告：《" + existing.getTitle() + "》");
    }
}
