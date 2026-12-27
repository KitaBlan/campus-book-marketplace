package com.campus.bookmarket.channel.moderation;

import com.campus.bookmarket.service.ModerationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * Mock 图片审核：复用本地敏感词库检查文件名，行为可预期，便于自动化测试。
 *
 * <p>真实渠道接入点：实现 {@link ImageModerationGateway}，把 provider 注册为
 * IMAGE_MODERATION_PROVIDER 对应的 Bean，并在 production 模式生效；启动校验会检查
 * 是否存在匹配的 Gateway Bean（见 ProductionBeanGuard）。本仓库不实现真实渠道。</p>
 */
@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "app.channel.mode", havingValue = "mock", matchIfMissing = true)
public class MockImageModerationGateway implements ImageModerationGateway {

    private final ModerationService moderationService;

    /** keyword：仅敏感词命中进人工；manual：正常图片也进 pending，由管理员放行。 */
    @Value("${app.channel.moderation.mock.mode:keyword}")
    private String mode;

    @Override
    public String provider() {
        return "mock";
    }

    @Override
    public Result check(ImageCommand command) {
        ModerationService.Result result = moderationService.checkForReview(command.filename());
        if (result.action() == ModerationService.Action.REJECT) {
            return new Result(Action.REJECT, result.hits(), "命中敏感词");
        }
        if ("manual".equalsIgnoreCase(mode)) {
            return new Result(Action.MANUAL_REVIEW, result.hits(), "manual 模式：等待管理员审核");
        }
        Action action = switch (result.action()) {
            case REJECT -> Action.REJECT;
            case MANUAL_REVIEW -> Action.MANUAL_REVIEW;
            case APPROVE -> Action.APPROVE;
        };
        return new Result(action, result.hits(), result.hits().isEmpty() ? null : "命中敏感词");
    }
}
