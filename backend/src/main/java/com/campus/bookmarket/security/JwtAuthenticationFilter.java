package com.campus.bookmarket.security;

import com.campus.bookmarket.common.ErrorWriter;
import com.campus.bookmarket.common.MessageBundle;
import com.campus.bookmarket.entity.User;
import com.campus.bookmarket.mapper.UserMapper;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.slf4j.MDC;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Component
@RequiredArgsConstructor
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private final JwtUtil jwtUtil;
    private final UserMapper userMapper;
    private final MessageBundle messages;

    /** 用户信息缓存，减少每次请求查库；5 分钟过期，防止内存无限增长 */
    private final Map<Long, CacheEntry> cache = new ConcurrentHashMap<>();
    private long lastClean = System.currentTimeMillis();

    private record CacheEntry(User user, long expireAt) {
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        String header = request.getHeader("Authorization");
        if (StringUtils.hasText(header) && header.startsWith("Bearer ")) {
            String token = header.substring(7);
            try {
                var claims = jwtUtil.parse(token);
                Long userId = claims.get("userId", Long.class);
                Integer version = claims.get("tokenVersion", Integer.class);
                User user = loadUser(userId);
                if (user == null || user.getStatus() == null || user.getStatus() != 1
                        || !user.getTokenVersion().equals(version)) {
                    ErrorWriter.write(response, 401, messages.get("登录状态已失效，请重新登录"));
                    return;
                }
                LoginUser principal = new LoginUser(user.getId(), user.getUsername(), user.getRole());
                UsernamePasswordAuthenticationToken auth = new UsernamePasswordAuthenticationToken(
                        principal, null, List.of(new SimpleGrantedAuthority("ROLE_" + user.getRole())));
                SecurityContextHolder.getContext().setAuthentication(auth);
                MDC.put("userId", String.valueOf(user.getId()));
            } catch (Exception e) {
                ErrorWriter.write(response, 401, messages.get("认证失败：令牌无效或已过期"));
                return;
            }
        }
        filterChain.doFilter(request, response);
    }

    private User loadUser(Long userId) {
        long now = System.currentTimeMillis();
        CacheEntry entry = cache.get(userId);
        if (entry != null && entry.expireAt() > now) {
            return entry.user();
        }
        User user = userMapper.selectById(userId);
        if (user != null) {
            cache.put(userId, new CacheEntry(user, now + 5 * 60 * 1000L));
        }
        if (now - lastClean > 5 * 60 * 1000L) {
            cache.entrySet().removeIf(e -> e.getValue().expireAt() < now);
            lastClean = now;
        }
        return user;
    }

    /** 修改密码、禁用账号、注销时主动失效缓存 */
    public void evict(Long userId) {
        cache.remove(userId);
    }
}
