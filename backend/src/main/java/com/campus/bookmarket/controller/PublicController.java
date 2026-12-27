package com.campus.bookmarket.controller;

import com.campus.bookmarket.common.Result;
import com.campus.bookmarket.mapper.BookMapper;
import com.campus.bookmarket.mapper.OrdersMapper;
import com.campus.bookmarket.mapper.UserMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/public")
@RequiredArgsConstructor
public class PublicController {

    private final UserMapper userMapper;
    private final BookMapper bookMapper;
    private final OrdersMapper ordersMapper;

    @GetMapping("/stats")
    public Result<Map<String, Object>> stats() {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("userCount", userMapper.selectCount(null));
        map.put("bookCount", bookMapper.countByStatus("approved"));
        map.put("orderCount", ordersMapper.selectCount(null));
        map.put("completedCount", ordersMapper.selectCount(
                new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<com.campus.bookmarket.entity.Orders>()
                        .eq(com.campus.bookmarket.entity.Orders::getStatus, "completed")));
        return Result.ok(map);
    }
}
