package com.campusbook.config;

import jakarta.servlet.*;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletRequestWrapper;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.util.HtmlUtils;

import java.io.IOException;
import java.util.Map;
import java.util.stream.Collectors;

@Component
@Order(1)
public class XssFilter implements Filter {

    @Override
    public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain)
            throws IOException, ServletException {
        if (request instanceof HttpServletRequest httpReq) {
            String contentType = httpReq.getContentType();
            if (contentType != null && contentType.contains("multipart/form-data")) {
                chain.doFilter(request, response);
                return;
            }
            chain.doFilter(new XssRequestWrapper(httpReq), response);
        } else {
            chain.doFilter(request, response);
        }
    }

    private static class XssRequestWrapper extends HttpServletRequestWrapper {
        public XssRequestWrapper(HttpServletRequest request) {
            super(request);
        }

        @Override
        public String getParameter(String name) {
            String value = super.getParameter(name);
            return sanitize(value);
        }

        @Override
        public String[] getParameterValues(String name) {
            String[] values = super.getParameterValues(name);
            if (values == null) return null;
            for (int i = 0; i < values.length; i++) {
                values[i] = sanitize(values[i]);
            }
            return values;
        }

        @Override
        public Map<String, String[]> getParameterMap() {
            return super.getParameterMap().entrySet().stream()
                    .collect(Collectors.toMap(
                            Map.Entry::getKey,
                            e -> {
                                String[] values = e.getValue();
                                for (int i = 0; i < values.length; i++) {
                                    values[i] = sanitize(values[i]);
                                }
                                return values;
                            }));
        }

        private String sanitize(String value) {
            if (value == null) return null;
            return HtmlUtils.htmlEscape(value);
        }
    }
}
