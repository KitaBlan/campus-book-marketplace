package com.campusbook.service.impl;

import com.campusbook.common.BusinessException;
import com.campusbook.service.FileService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.File;
import java.io.IOException;
import java.util.UUID;

@Slf4j
@Service
public class FileServiceImpl implements FileService {

    private static final long MAX_IMAGE_SIZE = 10 * 1024 * 1024L;

    @Value("${upload.path:uploads}")
    private String uploadPath;

    @Override
    public String uploadImage(MultipartFile file) {
        if (file.isEmpty()) {
            throw new BusinessException(400, "文件不能为空");
        }
        if (file.getSize() > MAX_IMAGE_SIZE) {
            throw new BusinessException(400, "图片不能超过10MB");
        }
        String contentType = file.getContentType();
        if (contentType == null || !contentType.toLowerCase().startsWith("image/")) {
            throw new BusinessException(400, "只能上传图片文件");
        }

        String fn = file.getOriginalFilename();
        if (fn == null || fn.isEmpty()) {
            throw new BusinessException(400, "文件名不能为空");
        }

        String ext = "";
        int dot = fn.lastIndexOf('.');
        if (dot > 0) ext = fn.substring(dot).toLowerCase();
        if (!ext.matches("\\.(jpg|jpeg|png|gif|bmp|webp)$")) {
            throw new BusinessException(400, "不支持的图片格式: " + ext);
        }

        String name = UUID.randomUUID().toString().replace("-", "") + ext;

        try {
            // Resolve absolute path from working directory
            File base = new File(uploadPath);
            if (!base.isAbsolute()) {
                base = new File(System.getProperty("user.dir"), uploadPath);
            }
            File dir = new File(base, "books");
            if (!dir.exists() && !dir.mkdirs()) {
                throw new IOException("无法创建目录: " + dir.getAbsolutePath());
            }
            File target = new File(dir, name);
            file.transferTo(target);
            log.info("上传成功: {}", target.getAbsolutePath());
            return "/uploads/books/" + name;
        } catch (IOException e) {
            log.error("上传失败: {}", e.getMessage());
            throw new BusinessException(500, "文件上传失败: " + e.getMessage());
        }
    }
}
