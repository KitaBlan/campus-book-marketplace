package com.campus.bookmarket.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.campus.bookmarket.entity.AfterSale;
import com.campus.bookmarket.entity.ContentReport;
import com.campus.bookmarket.entity.User;
import com.campus.bookmarket.mapper.AfterSaleMapper;
import com.campus.bookmarket.mapper.BookMapper;
import com.campus.bookmarket.mapper.ContentReportMapper;
import com.campus.bookmarket.mapper.OrdersMapper;
import com.campus.bookmarket.mapper.UserMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.*;

@Service
@RequiredArgsConstructor
public class AdminService {

    private final UserMapper userMapper;
    private final BookMapper bookMapper;
    private final OrdersMapper ordersMapper;
    private final AfterSaleMapper afterSaleMapper;
    private final ContentReportMapper contentReportMapper;

    public Map<String, Object> statistics() {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("userCount", userMapper.selectCount(null));
        map.put("bookCount", bookMapper.selectCount(null));
        map.put("orderCount", ordersMapper.selectCount(null));
        map.put("todayOrders", ordersMapper.countToday());
        map.put("totalAmount", ordersMapper.totalTradeAmount());
        map.put("pendingBooks", bookMapper.countByStatus("pending"));
        map.put("pendingAfterSales", afterSaleMapper.selectCount(new LambdaQueryWrapper<AfterSale>()
                .in(AfterSale::getStatus, "applied", "arbitrating", "returned")));
        map.put("pendingReports", contentReportMapper.selectCount(new LambdaQueryWrapper<ContentReport>()
                .eq(ContentReport::getStatus, "pending")));

        List<Map<String, Object>> raw = ordersMapper.last7DaysTrend();
        Map<String, Long> byDay = new HashMap<>();
        raw.forEach(r -> byDay.put(String.valueOf(r.get("day")), ((Number) r.get("count")).longValue()));
        List<Map<String, Object>> trend = new ArrayList<>();
        DateTimeFormatter fmt = DateTimeFormatter.ofPattern("MM-dd");
        for (int i = 6; i >= 0; i--) {
            String day = LocalDate.now().minusDays(i).format(fmt);
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("day", day);
            item.put("count", byDay.getOrDefault(day, 0L));
            trend.add(item);
        }
        map.put("orderTrend", trend);
        map.put("categoryDistribution", bookMapper.categoryDistribution());
        map.put("recentUsers", userMapper.selectList(new LambdaQueryWrapper<User>()
                        .orderByDesc(User::getCreatedAt).last("LIMIT 5")).stream()
                .map(u -> Map.of("id", u.getId(), "username", u.getUsername(),
                        "nickname", u.getNickname() == null ? "" : u.getNickname(),
                        "createdAt", u.getCreatedAt()))
                .toList());
        return map;
    }
}
