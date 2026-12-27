package com.campus.bookmarket.channel.storage;

import com.campus.bookmarket.common.BusinessException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;

/**
 * 本地磁盘对象存储（Mock）。目录结构与 /uploads/** 静态映射保持一致。
 */
@Slf4j
@Component
@ConditionalOnProperty(name = "app.channel.mode", havingValue = "mock", matchIfMissing = true)
public class LocalObjectStorage implements ObjectStorage {

    @Value("${app.upload.dir:./uploads}")
    private String uploadDir;

    @Value("${app.channel.storage.local.public-base-url:/uploads}")
    private String publicBaseUrl;

    @Override
    public String provider() {
        return "local";
    }

    @Override
    public StoredObject put(String key, InputStream stream, long size, String contentType) {
        Path root = Paths.get(uploadDir).toAbsolutePath().normalize();
        Path target = root.resolve(key).normalize();
        if (!target.startsWith(root)) {
            throw new BusinessException(400, "非法的存储路径");
        }
        try {
            Files.createDirectories(target.getParent());
            Files.copy(stream, target, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            log.error("本地对象存储写入失败 key={}", key, e);
            throw new BusinessException(500, "图片保存失败，请稍后重试");
        }
        return new StoredObject(key, publicUrl(key), size, contentType);
    }

    @Override
    public String publicUrl(String key) {
        return publicBaseUrl + "/" + key;
    }

    @Override
    public InputStream open(String key) {
        Path root = Paths.get(uploadDir).toAbsolutePath().normalize();
        Path target = root.resolve(key).normalize();
        if (!target.startsWith(root) || !Files.exists(target)) {
            throw new BusinessException(404, "文件不存在");
        }
        try {
            return Files.newInputStream(target);
        } catch (IOException e) {
            throw new BusinessException(404, "文件不存在");
        }
    }

    @Override
    public void delete(String key) {
        try {
            Files.deleteIfExists(Paths.get(uploadDir).toAbsolutePath().normalize().resolve(key));
        } catch (IOException e) {
            log.warn("本地对象删除失败 key={}", key, e);
        }
    }
}
