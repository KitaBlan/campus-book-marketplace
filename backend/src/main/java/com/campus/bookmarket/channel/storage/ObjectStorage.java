package com.campus.bookmarket.channel.storage;

import java.io.InputStream;

/**
 * 对象存储适配器。Mock 实现写入本地磁盘；生产可替换为阿里云 OSS / S3。
 */
public interface ObjectStorage {

    String provider();

    StoredObject put(String key, InputStream stream, long size, String contentType);

    /** 读取对象内容（用于审核转存与管理员预览）。 */
    InputStream open(String key);

    String publicUrl(String key);

    void delete(String key);

    record StoredObject(String key, String url, long size, String contentType) {
    }
}
