package com.campus.bookmarket.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campus.bookmarket.common.BusinessException;
import com.campus.bookmarket.common.PageResult;
import com.campus.bookmarket.dto.ReviewRequest;
import com.campus.bookmarket.dto.ReviewVO;
import com.campus.bookmarket.entity.Book;
import com.campus.bookmarket.entity.Orders;
import com.campus.bookmarket.entity.Review;
import com.campus.bookmarket.entity.User;
import com.campus.bookmarket.mapper.BookMapper;
import com.campus.bookmarket.mapper.OrdersMapper;
import com.campus.bookmarket.mapper.ReviewMapper;
import com.campus.bookmarket.mapper.UserMapper;
import com.campus.bookmarket.util.SafeText;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class ReviewService {

    private final ReviewMapper reviewMapper;
    private final OrdersMapper ordersMapper;
    private final UserMapper userMapper;
    private final BookMapper bookMapper;
    private final UserService userService;
    private final NotificationService notificationService;
    private final ModerationService moderationService;

    @Transactional
    public void create(Long userId, ReviewRequest req) {
        Orders order = ordersMapper.selectById(req.getOrderId());
        if (order == null) {
            throw new BusinessException(404, "订单不存在");
        }
        boolean isBuyer = order.getBuyerId().equals(userId);
        boolean isSeller = order.getSellerId().equals(userId);
        if (!isBuyer && !isSeller) {
            throw new BusinessException(403, "只有交易双方可以评价");
        }
        if (!"received".equals(order.getStatus()) && !"completed".equals(order.getStatus())) {
            throw new BusinessException("订单完成后才能评价");
        }
        Long target = isBuyer ? order.getSellerId() : order.getBuyerId();
        if (reviewMapper.selectCount(new LambdaQueryWrapper<Review>()
                .eq(Review::getOrderId, order.getId()).eq(Review::getFromUserId, userId)) > 0) {
            throw new BusinessException("你已经评价过该订单");
        }
        String content = SafeText.cleanAndTrim(req.getContent());
        ModerationService.Result moderation = moderationService.checkForReview(content);
        Review review = new Review();
        review.setOrderId(order.getId());
        review.setFromUserId(userId);
        review.setToUserId(target);
        review.setRating(req.getRating());
        review.setContent(content);
        review.setStatus(moderation.action() == ModerationService.Action.REJECT ? "rejected"
                : moderation.action() == ModerationService.Action.MANUAL_REVIEW ? "pending" : "approved");
        review.setModerationNote(moderation.hits().isEmpty() ? null
                : "命中敏感词 " + moderation.hits().size() + " 个");
        review.setModeratedAt(LocalDateTime.now());
        try {
            reviewMapper.insert(review);
        } catch (DuplicateKeyException e) {
            throw new BusinessException("你已经评价过该订单");
        }
        if ("approved".equals(review.getStatus())) {
            afterApproved(review, target, order);
        } else if ("rejected".equals(review.getStatus())) {
            notificationService.create(target, "收到一条被拦截的评价",
                    "订单 " + order.getOrderNo() + " 的评价因包含违规内容已被系统拦截。", "review", order.getId());
        } else {
            notificationService.create(target, "收到新的交易评价",
                    "订单 " + order.getOrderNo() + " 的评价正在审核中，审核通过后展示。", "review", order.getId());
        }
        log.info("review_created orderNo={} status={} maxLevel={}",
                order.getOrderNo(), review.getStatus(), moderation.maxLevel());
    }

    private void afterApproved(Review review, Long target, Orders order) {
        userService.recalcCredit(target);
        notificationService.create(target, "收到新的交易评价",
                "你在订单 " + order.getOrderNo() + " 中收到 " + review.getRating() + " 星评价。",
                "review", order.getId());
    }

    public PageResult<Review> adminPage(String status, int page, int size) {
        LambdaQueryWrapper<Review> qw = new LambdaQueryWrapper<Review>().orderByDesc(Review::getCreatedAt);
        if (StringUtils.hasText(status) && !"all".equals(status)) {
            qw.eq(Review::getStatus, status);
        }
        Page<Review> p = reviewMapper.selectPage(new Page<>(page, size), qw);
        return PageResult.of(p.getRecords(), p.getTotal(), page, size);
    }

    /** 人工审核：通过则展示并重算信用分，拒绝则保持隐藏 */
    @Transactional
    public void moderate(Long adminId, Long id, String action, String note) {
        Review review = reviewMapper.selectById(id);
        if (review == null) {
            throw new BusinessException(404, "评价不存在");
        }
        if ("approve".equals(action)) {
            review.setStatus("approved");
            review.setModerationNote(note == null ? "人工审核通过" : SafeText.cleanAndTrim(note));
            review.setModeratedAt(LocalDateTime.now());
            reviewMapper.updateById(review);
            userService.recalcCredit(review.getToUserId());
        } else if ("reject".equals(action)) {
            review.setStatus("rejected");
            review.setModerationNote(note == null ? "人工审核拒绝" : SafeText.cleanAndTrim(note));
            review.setModeratedAt(LocalDateTime.now());
            reviewMapper.updateById(review);
            userService.recalcCredit(review.getToUserId());
        } else {
            throw new BusinessException("不支持的审核动作");
        }
        notificationService.create(review.getFromUserId(), "评价审核结果",
                "你的评价" + ("approve".equals(action) ? "已通过审核。" : "未通过审核。"), "review", id);
        log.info("review_moderated reviewId={} action={} adminId={}", id, action, adminId);
    }

    public List<ReviewVO> byUser(Long userId) {
        List<Review> reviews = reviewMapper.selectList(new LambdaQueryWrapper<Review>()
                .eq(Review::getToUserId, userId).eq(Review::getStatus, "approved")
                .orderByDesc(Review::getCreatedAt).last("LIMIT 100"));
        return enrich(reviews);
    }

    public List<ReviewVO> byBook(Long bookId) {
        Book book = bookMapper.selectById(bookId);
        if (book == null) {
            return List.of();
        }
        return byUser(book.getSellerId());
    }

    public Map<String, Object> stats(Long userId) {
        Map<String, Object> stats = reviewMapper.creditStats(userId);
        long total = stats.get("total") == null ? 0 : ((Number) stats.get("total")).longValue();
        long good = stats.get("goodCount") == null ? 0 : ((Number) stats.get("goodCount")).longValue();
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("total", total);
        result.put("avgRating", total == 0 ? 0 : stats.get("avgRating"));
        result.put("goodRate", total == 0 ? 0 : Math.round(good * 1000.0 / total) / 10.0);
        return result;
    }

    private List<ReviewVO> enrich(List<Review> reviews) {
        if (reviews.isEmpty()) {
            return List.of();
        }
        Set<Long> ids = reviews.stream().map(Review::getFromUserId).collect(Collectors.toSet());
        Map<Long, User> users = userMapper.selectBatchIds(ids).stream()
                .collect(Collectors.toMap(User::getId, u -> u));
        return reviews.stream().map(r -> {
            ReviewVO vo = ReviewVO.from(r);
            User from = users.get(r.getFromUserId());
            if (from != null) {
                vo.setFromUserName(StringUtils.hasText(from.getNickname()) ? from.getNickname() : from.getUsername());
                vo.setFromUserAvatar(from.getAvatar());
            } else {
                vo.setFromUserName("已注销用户");
            }
            return vo;
        }).toList();
    }
}
