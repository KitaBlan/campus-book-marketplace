package com.campus.bookmarket.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.LocaleResolver;
import org.springframework.web.servlet.i18n.AcceptHeaderLocaleResolver;

import java.util.List;
import java.util.Locale;

/**
 * 通过 Accept-Language 协商语言，支持 zh-CN / en / ja / ko / es / fr。
 */
@Configuration
public class I18nConfig {

    @Bean
    public LocaleResolver localeResolver() {
        AcceptHeaderLocaleResolver resolver = new AcceptHeaderLocaleResolver();
        resolver.setDefaultLocale(Locale.SIMPLIFIED_CHINESE);
        resolver.setSupportedLocales(List.of(
                Locale.SIMPLIFIED_CHINESE,
                Locale.ENGLISH,
                Locale.US,
                Locale.UK,
                Locale.JAPANESE,
                Locale.KOREAN,
                new Locale("es"),
                new Locale("es", "ES"),
                Locale.FRENCH,
                Locale.FRANCE));
        return resolver;
    }
}
