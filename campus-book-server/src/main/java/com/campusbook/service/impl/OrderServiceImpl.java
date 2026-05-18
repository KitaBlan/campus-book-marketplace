package com.campusbook.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campusbook.common.BusinessException;
import com.campusbook.dto.OrderDTO;
import com.campusbook.entity.Book;
import com.campusbook.entity.Order;
import com.campusbook.mapper.BookMapper;
import com.campusbook.mapper.OrderMapper;
import com.campusbook.security.SecurityUtils;
import com.campusbook.service.NotificationService;
import com.campusbook.service.OrderService;
import com.campusbook.vo.OrderVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class OrderServiceImpl implements OrderService {

    private final OrderMapper orderMapper;
    private final BookMapper bookMapper;
    private final NotificationService notificationService;

    @Override
    @Transactional
    public Order createOrder(Long buyerId, OrderDTO dto) {
        Book book = bookMapper.selectById(dto.getBookId());
        if (book == null || Integer.valueOf(1).equals(book.getDeleted())) {
            throw new BusinessException(404, "书籍不存在");
        }
        if (!"approved".equals(book.getStatus())) {
            throw new BusinessException(400, "该书籍暂未上架，无法购买");
        }
        if (book.getUserId().equals(buyerId)) {
            throw new BusinessException(400, "不能购买自己的书籍");
        }

        // Create order
        Order order = new Order();
        order.setOrderNo(UUID.randomUUID().toString().replace("-", "").substring(0, 20).toUpperCase());
        order.setBuyerId(buyerId);
        order.setSellerId(book.getUserId());
        order.setBookId(book.getId());
        order.setAmount(book.getPrice());
        order.setStatus("pending");
        order.setRemark(dto.getRemark());
        if (dto.getAddressId() != null) {
            order.setAddressId(dto.getAddressId());
        }

        orderMapper.insert(order);
        markBookSold(book);
        notificationService.createNotification(book.getUserId(), "order",
                "新订单通知", "您的书籍《" + safeTitle(book.getTitle()) + "》已被下单，请及时处理", order.getId());
        return order;
    }

    private String safeTitle(String title) {
        return title != null ? title : "未知书籍";
    }

    @Override
    public OrderVO getOrderById(Long id, Long currentUserId) {
        Order order = orderMapper.selectById(id);
        if (order == null) {
            throw new BusinessException(404, "订单不存在");
        }
        if (!order.getBuyerId().equals(currentUserId) && !order.getSellerId().equals(currentUserId)) {
            if (!SecurityUtils.isAdmin()) {
                throw new BusinessException(403, "无权查看该订单");
            }
        }
        return orderMapper.selectOrderVO(id);
    }

    @Override
    public IPage<OrderVO> getUserOrders(Long userId, String role, int page, int pageSize, String status) {
        Page<OrderVO> pageObj = new Page<>(page, pageSize);
        return orderMapper.selectOrderVOByUserId(pageObj, userId, role, status);
    }

    @Override
    @Transactional
    public void updateOrderStatus(Long orderId, Long userId, String newStatus) {
        Order order = orderMapper.selectById(orderId);
        if (order == null) {
            throw new BusinessException(404, "订单不存在");
        }

        String currentStatus = order.getStatus();

        // Validate state transitions
        if ("cancelled".equals(newStatus) || "refunded".equals(newStatus)) {
            // Cancellation and refund handled in separate methods
            throw new BusinessException(400, "请使用专用的取消/退款接口");
        }

        switch (newStatus) {
            case "paid":
                if (!"pending".equals(currentStatus)) {
                    throw new BusinessException(400, "订单状态错误，无法付款");
                }
                if (!order.getBuyerId().equals(userId)) {
                    throw new BusinessException(403, "无权操作该订单");
                }
                order.setPayTime(LocalDateTime.now());
                order.setStatus(newStatus);
                int paidUpdated = orderMapper.updateById(order);
                if (paidUpdated == 0) {
                    throw new BusinessException(409, "订单状态已被他人修改，请刷新后重试");
                }
                notificationService.createNotification(order.getSellerId(), "order",
                        "买家已付款", "您的订单 " + order.getOrderNo() + " 已被买家付款，请及时发货", order.getId());
                return;

            case "shipped":
                if (!"paid".equals(currentStatus)) {
                    throw new BusinessException(400, "订单状态错误，无法发货");
                }
                if (!order.getSellerId().equals(userId)) {
                    throw new BusinessException(403, "只有卖家可以发货");
                }
                order.setShipTime(LocalDateTime.now());
                order.setStatus(newStatus);
                int shippedUpdated = orderMapper.updateById(order);
                if (shippedUpdated == 0) {
                    throw new BusinessException(409, "订单状态已被他人修改，请刷新后重试");
                }
                notificationService.createNotification(order.getBuyerId(), "order",
                        "订单已发货", "您的订单 " + order.getOrderNo() + " 已发货，请注意查收", order.getId());
                return;

            case "received":
                if (!"shipped".equals(currentStatus)) {
                    throw new BusinessException(400, "订单状态错误，无法收货");
                }
                if (!order.getBuyerId().equals(userId)) {
                    throw new BusinessException(403, "只有买家可以确认收货");
                }
                order.setReceiveTime(LocalDateTime.now());
                order.setStatus(newStatus);
                int receivedUpdated = orderMapper.updateById(order);
                if (receivedUpdated == 0) {
                    throw new BusinessException(409, "订单状态已被他人修改，请刷新后重试");
                }
                notificationService.createNotification(order.getSellerId(), "order",
                        "买家已收货", "您的订单 " + order.getOrderNo() + " 已被买家确认收货", order.getId());
                return;

            case "completed":
                if (!"received".equals(currentStatus)) {
                    throw new BusinessException(400, "订单状态错误，无法完成");
                }
                if (!order.getBuyerId().equals(userId)) {
                    throw new BusinessException(403, "只有买家可以完成订单");
                }
                order.setCompleteTime(LocalDateTime.now());
                order.setStatus(newStatus);
                int completedUpdated = orderMapper.updateById(order);
                if (completedUpdated == 0) {
                    throw new BusinessException(409, "订单状态已被他人修改，请刷新后重试");
                }
                notificationService.createNotification(order.getSellerId(), "order",
                        "订单已完成", "订单 " + order.getOrderNo() + " 已完成", order.getId());
                return;

            default:
                throw new BusinessException(400, "无效的订单状态");
        }
    }

    @Override
    @Transactional
    public void cancelOrder(Long orderId, Long userId) {
        Order order = orderMapper.selectById(orderId);
        if (order == null) {
            throw new BusinessException(404, "订单不存在");
        }

        if (!"pending".equals(order.getStatus())) {
            throw new BusinessException(400, "当前订单状态不允许取消");
        }

        if (!order.getBuyerId().equals(userId)) {
            throw new BusinessException(403, "无权取消该订单");
        }

        order.setStatus("cancelled");
        order.setCancelTime(LocalDateTime.now());
        int updated = orderMapper.updateById(order);
        if (updated == 0) {
            throw new BusinessException(409, "订单状态已被他人修改，请刷新后重试");
        }
        Book book = bookMapper.selectById(order.getBookId());
        if (book != null && "sold".equals(book.getStatus())) {
            book.setStatus("approved");
            bookMapper.updateById(book);
        }
    }

    @Override
    @Transactional
    public List<Order> createOrdersBatch(Long buyerId, List<Long> bookIds) {
        List<Long> distinctIds = bookIds.stream().distinct().toList();
        List<Order> orders = new ArrayList<>();
        for (Long bookId : distinctIds) {
            Book book = bookMapper.selectById(bookId);
            if (book == null || Integer.valueOf(1).equals(book.getDeleted())) {
                throw new BusinessException(404, "书籍不存在或已删除");
            }
            if (!"approved".equals(book.getStatus())) {
                throw new BusinessException(400, "《" + book.getTitle() + "》暂未上架，无法购买");
            }
            if (book.getUserId().equals(buyerId)) {
                throw new BusinessException(400, "不能购买自己的书籍");
            }
            Order order = new Order();
            order.setOrderNo(UUID.randomUUID().toString().replace("-", "").substring(0, 20).toUpperCase());
            order.setBuyerId(buyerId);
            order.setSellerId(book.getUserId());
            order.setBookId(book.getId());
            order.setAmount(book.getPrice());
            order.setStatus("pending");
            orderMapper.insert(order);
            markBookSold(book);
            notificationService.createNotification(book.getUserId(), "order",
                    "新订单通知", "您的书籍《" + safeTitle(book.getTitle()) + "》已被下单", order.getId());
            orders.add(order);
        }
        return orders;
    }

    private void markBookSold(Book book) {
        book.setStatus("sold");
        int updated = bookMapper.updateById(book);
        if (updated == 0) {
            throw new BusinessException(409, "该书籍刚刚被其他用户下单，请选择其他书籍");
        }
    }
}
