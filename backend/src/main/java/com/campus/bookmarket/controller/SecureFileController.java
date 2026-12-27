package com.campus.bookmarket.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.campus.bookmarket.common.BusinessException;
import com.campus.bookmarket.entity.ModerationAsset;
import com.campus.bookmarket.mapper.ModerationAssetMapper;
import com.campus.bookmarket.security.LoginUser;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

/**
 * 售后/举报凭证不通过静态目录公开：必须登录，且仅上传者本人或管理员可读取。
 */
@RestController
@RequiredArgsConstructor
public class SecureFileController {

    private final ModerationAssetMapper assetMapper;

    @Value("${app.upload.dir:./uploads}")
    private String uploadDir;

    @GetMapping("/uploads/${app.upload.evidence-dir:evidence}/**")
    public ResponseEntity<ByteArrayResource> evidence(HttpServletRequest request) throws Exception {
        LoginUser user = currentUser();
        String uri = request.getRequestURI();
        String url = uri.startsWith("/uploads/") ? uri : "/uploads/" + uri;
        ModerationAsset asset = assetMapper.selectOne(new LambdaQueryWrapper<ModerationAsset>()
                .eq(ModerationAsset::getUrl, url).last("LIMIT 1"));
        if (asset == null) {
            throw new BusinessException(404, "文件不存在");
        }
        if (!"ADMIN".equals(user.getRole()) && !asset.getUserId().equals(user.getId())) {
            throw new BusinessException(403, "无权查看该凭证");
        }
        String key = url.substring("/uploads/".length());
        Path root = Paths.get(uploadDir).toAbsolutePath().normalize();
        Path file = root.resolve(key).normalize();
        if (!file.startsWith(root) || !Files.exists(file)) {
            throw new BusinessException(404, "文件不存在");
        }
        byte[] bytes = Files.readAllBytes(file);
        MediaType mediaType = asset.getContentType() == null
                ? MediaType.APPLICATION_OCTET_STREAM
                : MediaType.parseMediaType(asset.getContentType());
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "inline")
                .header("X-Content-Type-Options", "nosniff")
                .contentType(mediaType)
                .body(new ByteArrayResource(bytes));
    }

    private LoginUser currentUser() {
        var auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !(auth.getPrincipal() instanceof LoginUser loginUser)) {
            throw new BusinessException(401, "请先登录");
        }
        return loginUser;
    }
}
