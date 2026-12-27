package com.campus.bookmarket.service;

import com.campus.bookmarket.entity.User;
import com.campus.bookmarket.mapper.ReviewMapper;
import com.campus.bookmarket.mapper.UserMapper;
import com.campus.bookmarket.security.JwtAuthenticationFilter;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.Map;

/**
 * 信用分计算独立成服务，避免 UserService 与 VerificationService 循环依赖。
 */
@Service
@RequiredArgsConstructor
public class CreditService {

    private final UserMapper userMapper;
    private final ReviewMapper reviewMapper;
    private final JwtAuthenticationFilter jwtAuthenticationFilter;

    public void recalc(Long userId) {
        User user = userMapper.selectById(userId);
        if (user == null) {
            return;
        }
        Map<String, Object> stats = reviewMapper.creditStats(userId);
        long total = stats.get("total") == null ? 0 : ((Number) stats.get("total")).longValue();
        long good = stats.get("goodCount") == null ? 0 : ((Number) stats.get("goodCount")).longValue();
        long bad = stats.get("badCount") == null ? 0 : ((Number) stats.get("badCount")).longValue();
        double score = 60;
        if (total > 0) {
            score += (good * 1.0 / total) * 30;
            score += Math.min(total * 2, 20);
        }
        if (StringUtils.hasText(user.getRealName())) {
            score += 10;
        }
        score -= bad * 5;
        user.setCreditScore((int) Math.round(Math.max(0, Math.min(100, score))));
        userMapper.updateById(user);
        jwtAuthenticationFilter.evict(userId);
    }
}
