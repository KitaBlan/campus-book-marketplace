package com.campus.bookmarket.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.nio.file.Path;
import java.nio.file.Paths;

@Configuration
public class WebConfig implements WebMvcConfigurer {

    @Value("${app.upload.dir}")
    private String uploadDir;

    @Value("${app.upload.book-dir:book}")
    private String bookDir;

    @Value("${app.upload.avatar-dir:avatar}")
    private String avatarDir;

    @Value("${app.upload.cover-dir:covers}")
    private String coverDir;

    private final ConsentInterceptor consentInterceptor;

    public WebConfig(ConsentInterceptor consentInterceptor) {
        this.consentInterceptor = consentInterceptor;
    }

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        Path dir = Paths.get(uploadDir).toAbsolutePath().normalize();
        // 只公开书籍与头像目录；售后/举报凭证必须走 SecureFileController 鉴权，绝不静态暴露。
        registry.addResourceHandler("/uploads/" + bookDir + "/**")
                .addResourceLocations("file:" + dir.resolve(bookDir) + "/");
        registry.addResourceHandler("/uploads/" + avatarDir + "/**")
                .addResourceLocations("file:" + dir.resolve(avatarDir) + "/");
        // demo seed 使用的内置封面目录，与上传书籍图同属公开素材。
        registry.addResourceHandler("/uploads/" + coverDir + "/**")
                .addResourceLocations("file:" + dir.resolve(coverDir) + "/");
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(consentInterceptor).addPathPatterns("/api/**");
    }
}
