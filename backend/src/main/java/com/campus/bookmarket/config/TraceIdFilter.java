package com.campus.bookmarket.config;

import com.campus.bookmarket.util.IpUtil;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.UUID;

/**
 * 为每个请求生成/透传 traceId，写入 MDC 与响应头，并输出一条结构化访问日志。
 * 上游网关传入 X-Request-Id 时直接复用，便于全链路排查。
 */
@Slf4j
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class TraceIdFilter extends OncePerRequestFilter {

    public static final String TRACE_ID = "traceId";
    public static final String REQUEST_ID_HEADER = "X-Request-Id";
    public static final String RESPONSE_HEADER = "X-Trace-Id";

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        String traceId = request.getHeader(REQUEST_ID_HEADER);
        if (!valid(traceId)) {
            traceId = UUID.randomUUID().toString().replace("-", "").substring(0, 16);
        }
        MDC.put(TRACE_ID, traceId);
        response.setHeader(RESPONSE_HEADER, traceId);
        long start = System.currentTimeMillis();
        int status = 500;
        try {
            filterChain.doFilter(request, response);
            status = response.getStatus();
        } finally {
            long cost = System.currentTimeMillis() - start;
            String path = request.getRequestURI();
            if (!path.startsWith("/actuator")) {
                String query = request.getQueryString();
                log.info("http_request method={} path={} query={} status={} durationMs={} ip={} userAgent=\"{}\"",
                        request.getMethod(), path, sanitizeQuery(query), status, cost,
                        IpUtil.getIp(request), safe(request.getHeader("User-Agent")));
            }
            MDC.clear();
        }
    }

    private boolean valid(String traceId) {
        return StringUtils.hasText(traceId) && traceId.length() <= 64 && traceId.matches("[A-Za-z0-9._-]+");
    }

    private String clientIp(HttpServletRequest request) {
        return IpUtil.getIp(request);
    }

    /** 查询串可能携带 token/code/身份证等敏感值，落日志前统一脱敏。 */
    private String sanitizeQuery(String query) {
        if (query == null || query.isBlank()) {
            return "";
        }
        String sanitized = query.replaceAll(
                "(?i)(token|password|passwd|secret|code|idNo|id_no|idCard)=([^&]*)", "$1=***");
        return sanitized.length() > 300 ? sanitized.substring(0, 300) : sanitized;
    }

    private String safe(String value) {
        if (value == null) {
            return "";
        }
        return value.length() > 120 ? value.substring(0, 120) : value.replace("\"", "'");
    }
}
