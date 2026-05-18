package com.campusbook.controller;

import com.campusbook.common.Result;
import com.campusbook.dto.OrderDTO;
import com.campusbook.security.SecurityUtils;
import com.campusbook.service.OrderService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/order")
@RequiredArgsConstructor
public class OrderController {

    private final OrderService orderService;

    @PostMapping
    public Result<?> createOrder(@Valid @RequestBody OrderDTO dto) {
        if (SecurityUtils.isAdmin()) {
            return Result.error(403, "管理员不能下单，请使用普通用户账号");
        }
        Long userId = SecurityUtils.getCurrentUserId();
        return Result.success(orderService.createOrder(userId, dto));
    }

    @PostMapping("/batch")
    public Result<?> createOrdersBatch(@RequestBody Map<String, List<Long>> params) {
        if (SecurityUtils.isAdmin()) {
            return Result.error(403, "管理员不能下单，请使用普通用户账号");
        }
        Long userId = SecurityUtils.getCurrentUserId();
        List<Long> bookIds = params.get("bookIds");
        if (bookIds == null || bookIds.isEmpty()) {
            return Result.error(400, "请选择要购买的书籍");
        }
        return Result.success(orderService.createOrdersBatch(userId, bookIds));
    }

    @GetMapping("/list")
    public Result<?> getUserOrders(@RequestParam(defaultValue = "buyer") String role,
                                   @RequestParam(defaultValue = "1") int page,
                                   @RequestParam(defaultValue = "10") int pageSize,
                                   @RequestParam(required = false) String status) {
        Long userId = SecurityUtils.getCurrentUserId();
        return Result.success(orderService.getUserOrders(userId, role, page, pageSize, status));
    }

    @GetMapping("/{id}")
    public Result<?> getOrderById(@PathVariable Long id) {
        Long userId = SecurityUtils.getCurrentUserId();
        return Result.success(orderService.getOrderById(id, userId));
    }

    @PutMapping("/{id}/status")
    public Result<?> updateOrderStatus(@PathVariable Long id, @RequestBody Map<String, String> params) {
        Long userId = SecurityUtils.getCurrentUserId();
        String status = params.get("status");
        if (status == null || status.isEmpty()) {
            return Result.error(400, "订单状态不能为空");
        }
        orderService.updateOrderStatus(id, userId, status);
        return Result.success();
    }

    @PutMapping("/{id}/cancel")
    public Result<?> cancelOrder(@PathVariable Long id) {
        Long userId = SecurityUtils.getCurrentUserId();
        orderService.cancelOrder(id, userId);
        return Result.success();
    }

}
