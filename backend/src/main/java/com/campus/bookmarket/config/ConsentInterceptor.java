package com.campus.bookmarket.config;

import com.campus.bookmarket.common.BusinessException;
import com.campus.bookmarket.security.LoginUser;
import com.campus.bookmarket.service.ConsentService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

/**
 * 撤回同意或政策升级后，限制交易、发布、聊天等写操作；只读浏览与隐私中心不受影响。
 */
@Component
@RequiredArgsConstructor
public class ConsentInterceptor implements HandlerInterceptor {

    private final ConsentService consentService;

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        if (!"GET".equalsIgnoreCase(request.getMethod()) && !"OPTIONS".equalsIgnoreCase(request.getMethod())) {
            Authentication auth = SecurityContextHolder.getContext().getAuthentication();
            if (auth != null && auth.getPrincipal() instanceof LoginUser loginUser) {
                String path = request.getRequestURI();
                if (!path.startsWith("/api/privacy")
                        && !path.equals("/api/user/login")
                        && !path.equals("/api/user/register")
                        && !path.equals("/api/user/password")
                        && !path.startsWith("/api/verification/sms")
                        && !path.startsWith("/api/payments/callback/")) {
                    consentService.requireActive(loginUser.getId());
                }
            }
        }
        return true;
    }
}
