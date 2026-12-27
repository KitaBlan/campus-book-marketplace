package com.campus.bookmarket.util;

import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * 业务单号生成：前缀 + 时间戳 + 随机位，保证可读且冲突概率极低。
 * 数据库唯一索引是最终兜底。
 */
public final class BizNo {

    private static final DateTimeFormatter FORMAT = DateTimeFormatter.ofPattern("yyyyMMddHHmmss");
    private static final SecureRandom RANDOM = new SecureRandom();

    private BizNo() {
    }

    public static String next(String prefix) {
        return prefix + LocalDateTime.now().format(FORMAT) + String.format("%06d", RANDOM.nextInt(1_000_000));
    }
}
