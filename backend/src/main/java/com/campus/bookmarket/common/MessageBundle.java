package com.campus.bookmarket.common;

import lombok.RequiredArgsConstructor;
import org.springframework.context.MessageSource;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.stereotype.Component;

import java.util.Locale;

/**
 * 统一的消息翻译入口。
 *
 * <p>历史代码里的业务异常直接携带中文文案，因此消息键即为中文原文；
 * 新增代码建议使用语义键（如 {@code error.payment.not_found}）。
 * 找不到对应语言时回退到中文，保证任何情况下都有可读消息。</p>
 */
@Component
@RequiredArgsConstructor
public class MessageBundle {

    private final MessageSource messageSource;

    public String get(String codeOrText, Object... args) {
        return get(codeOrText, LocaleContextHolder.getLocale(), args);
    }

    public String get(String codeOrText, Locale locale, Object... args) {
        if (codeOrText == null || codeOrText.isBlank()) {
            return codeOrText;
        }
        Locale target = locale == null ? Locale.SIMPLIFIED_CHINESE : locale;
        return messageSource.getMessage(codeOrText, args, codeOrText, target);
    }
}
