package com.campus.bookmarket.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.campus.bookmarket.entity.SensitiveWord;
import com.campus.bookmarket.mapper.SensitiveWordMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/**
 * 本地敏感词审核。词库来自 sensitive_word 表（默认内置常见违规词），
 * 每 5 分钟自动刷新，无需重启即可生效。
 *
 * <p>等级约定：1 提示 / 2 人工审核 / 3 直接拦截。真实业务可替换为云内容安全服务，
 * 只需保持 {@link Result} 契约不变。</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ModerationService {

    private final SensitiveWordMapper sensitiveWordMapper;

    @Value("${app.moderation.review-manual-threshold:2}")
    private int reviewManualThreshold;

    @Value("${app.moderation.review-reject-threshold:3}")
    private int reviewRejectThreshold;

    @Value("${app.moderation.chat-block-threshold:2}")
    private int chatBlockThreshold;

    private volatile List<SensitiveWord> words = List.of();
    private volatile long loadedAt = 0;

    public record Result(int maxLevel, List<String> hits, Action action) {
    }

    public enum Action {
        APPROVE, MANUAL_REVIEW, REJECT
    }

    /** 评价/书籍描述等可事后审核的场景 */
    public Result checkForReview(String text) {
        List<String> hits = new ArrayList<>();
        int maxLevel = match(text, hits);
        Action action = maxLevel >= reviewRejectThreshold ? Action.REJECT
                : maxLevel >= reviewManualThreshold ? Action.MANUAL_REVIEW : Action.APPROVE;
        return new Result(maxLevel, hits, action);
    }

    /** 聊天等即时消息场景：命中高危词直接拒绝发送 */
    public Result checkForChat(String text) {
        List<String> hits = new ArrayList<>();
        int maxLevel = match(text, hits);
        Action action = maxLevel >= chatBlockThreshold ? Action.REJECT : Action.APPROVE;
        return new Result(maxLevel, hits, action);
    }

    /** 命中的最高等级；0 表示未命中 */
    public int maxLevel(String text) {
        return match(text, new ArrayList<>());
    }

    private int match(String text, List<String> hits) {
        if (!StringUtils.hasText(text)) {
            return 0;
        }
        String normalized = normalize(text);
        int max = 0;
        for (SensitiveWord word : words()) {
            String w = normalize(word.getWord());
            if (!w.isEmpty() && normalized.contains(w)) {
                hits.add(word.getWord());
                max = Math.max(max, word.getLevel() == null ? 1 : word.getLevel());
            }
        }
        return max;
    }

    /** 归一化：NFKC 全角转半角、转小写，去掉空白/标点/符号/零宽字符，防止“加 微 信”绕过。 */
    String normalize(String text) {
        if (text == null) {
            return "";
        }
        return java.text.Normalizer.normalize(text, java.text.Normalizer.Form.NFKC)
                .toLowerCase(Locale.ROOT)
                .replaceAll("[\\p{Cf}\\s\\p{P}\\p{S}]", "");
    }

    private List<SensitiveWord> words() {
        long now = Instant.now().toEpochMilli();
        if (now - loadedAt > 300_000L) {
            List<SensitiveWord> loaded = sensitiveWordMapper.selectList(new LambdaQueryWrapper<SensitiveWord>()
                    .eq(SensitiveWord::getEnabled, 1));
            loaded.sort(Comparator.comparing(SensitiveWord::getId));
            words = loaded;
            loadedAt = now;
            log.info("sensitive_words_reloaded count={}", loaded.size());
        }
        return words;
    }

    /** 供管理端新增敏感词后立即刷新 */
    public void refresh() {
        loadedAt = 0;
        words();
    }
}
