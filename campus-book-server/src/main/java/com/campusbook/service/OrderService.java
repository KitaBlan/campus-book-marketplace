package com.campusbook.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.campusbook.dto.OrderDTO;
import com.campusbook.entity.Order;
import com.campusbook.vo.OrderVO;

import java.util.List;

public interface OrderService {
    Order createOrder(Long buyerId, OrderDTO dto);
    OrderVO getOrderById(Long id, Long currentUserId);
    IPage<OrderVO> getUserOrders(Long userId, String role, int page, int pageSize, String status);
    void updateOrderStatus(Long orderId, Long userId, String newStatus);
    void cancelOrder(Long orderId, Long userId);
    List<Order> createOrdersBatch(Long buyerId, List<Long> bookIds);
}
