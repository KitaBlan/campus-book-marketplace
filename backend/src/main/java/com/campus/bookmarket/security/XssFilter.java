package com.campus.bookmarket.security;

import jakarta.servlet.*;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletRequestWrapper;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.util.HtmlUtils;

import java.io.IOException;
import java.util.Arrays;

/**
 * XSS 参数过滤：对 URL 查询参数和表单参数进行 HTML 转义。
 * JSON 请求体中的文本字段在业务层通过 SafeText 工具转义。
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 10)
public class XssFilter implements Filter {

    @Override
    public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain)
            throws IOException, ServletException {
        if (request instanceof HttpServletRequest req) {
            String contentType = req.getContentType();
            if (contentType == null || !contentType.toLowerCase().startsWith("multipart/")) {
                chain.doFilter(new XssRequestWrapper(req), response);
                return;
            }
        }
        chain.doFilter(request, response);
    }

    static class XssRequestWrapper extends HttpServletRequestWrapper {

        XssRequestWrapper(HttpServletRequest request) {
            super(request);
        }

        @Override
        public String getParameter(String name) {
            return clean(super.getParameter(name));
        }

        @Override
        public String[] getParameterValues(String name) {
            String[] values = super.getParameterValues(name);
            if (values == null) {
                return null;
            }
            return Arrays.stream(values).map(XssRequestWrapper::clean).toArray(String[]::new);
        }

        @Override
        public String getHeader(String name) {
            if ("Authorization".equalsIgnoreCase(name)) {
                return super.getHeader(name);
            }
            return super.getHeader(name);
        }

        private static String clean(String value) {
            return value == null ? null : HtmlUtils.htmlEscape(value, "UTF-8");
        }
    }
}
