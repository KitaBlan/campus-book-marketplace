package com.campus.bookmarket.channel.moderation;

import java.util.List;

/**
 * 图片内容审核适配器。Mock 实现基于本地敏感词与文件名规则；
 * 生产可替换为云内容安全服务（如阿里云内容安全 / 腾讯云图片审核）。
 *
 * <p>业务层只依赖本接口：缺少实现时上传接口直接返回 503，production 启动阶段 fail-fast。</p>
 */
public interface ImageModerationGateway {

    String provider();

    Result check(ImageCommand command);

    record ImageCommand(Long userId, String filename, String contentType, long size, byte[] content) {
    }

    record Result(Action action, List<String> labels, String reason) {
    }

    enum Action {
        APPROVE, MANUAL_REVIEW, REJECT
    }
}
