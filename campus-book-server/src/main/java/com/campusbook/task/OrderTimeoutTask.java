package com.campusbook.task;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.campusbook.entity.Book;
import com.campusbook.entity.Order;
import com.campusbook.mapper.BookMapper;
import com.campusbook.mapper.OrderMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.List;

@Slf4j
@Component
@RequiredArgsConstructor
public class OrderTimeoutTask {

    private final OrderMapper orderMapper;
    private final BookMapper bookMapper;
    private static final int TIMEOUT_MINUTES = 30;

    @Scheduled(fixedRate = 300000)
    public void cancelTimeoutOrders() {
        LocalDateTime deadline = LocalDateTime.now().minusMinutes(TIMEOUT_MINUTES);
        List<Order> timeoutOrders = orderMapper.selectList(
                new LambdaQueryWrapper<Order>()
                        .eq(Order::getStatus, "pending")
                        .le(Order::getCreateTime, deadline));
        for (Order order : timeoutOrders) {
            order.setStatus("cancelled");
            order.setCancelTime(LocalDateTime.now());
            int updated = orderMapper.updateById(order);
            if (updated == 0) {
                log.warn("订单 {} 乐观锁冲突，跳过自动取消", order.getOrderNo());
                continue;
            }
            Book book = bookMapper.selectById(order.getBookId());
            if (book != null && "sold".equals(book.getStatus())) {
                book.setStatus("approved");
                bookMapper.updateById(book);
            }
            log.info("订单 {} 超时未付款，已自动取消", order.getOrderNo());
        }
    }
}
