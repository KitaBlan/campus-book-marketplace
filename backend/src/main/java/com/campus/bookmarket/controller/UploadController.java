package com.campus.bookmarket.controller;

import com.campus.bookmarket.common.Result;
import com.campus.bookmarket.service.FileStorageService;
import com.campus.bookmarket.util.CurrentUser;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.Map;

@RestController
@RequestMapping("/api/upload")
@RequiredArgsConstructor
public class UploadController {

    private final FileStorageService fileStorageService;

    @PostMapping("/image")
    public Result<Map<String, String>> upload(@RequestParam("file") MultipartFile file,
                                              @RequestParam(value = "scene", defaultValue = "book") String scene) {
        String url = fileStorageService.storeImage(file, CurrentUser.id(), scene);
        return Result.ok(Map.of("url", url));
    }
}
