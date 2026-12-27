package com.campus.bookmarket.util;

import org.springframework.web.util.HtmlUtils;

/**
 * 对 JSON 请求体中的文本字段做 HTML 转义后再入库，防止存储型 XSS。
 */
public final class SafeText {

    private SafeText() {
    }

    public static String clean(String text) {
        if (text == null) {
            return null;
        }
        return HtmlUtils.htmlEscape(text, "UTF-8");
    }

    public static String cleanAndTrim(String text) {
        String cleaned = clean(text);
        return cleaned == null ? null : cleaned.trim();
    }
}
