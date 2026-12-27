package com.campus.bookmarket;

import com.campus.bookmarket.channel.moderation.ImageModerationGateway;
import com.campus.bookmarket.channel.moderation.MockImageModerationGateway;
import com.campus.bookmarket.service.ModerationService;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** D10：Mock 图片审核的 manual 模式让正常图片进入管理员队列。 */
class MockImageModerationGatewayTest {

    private final ModerationService moderationService = mock(ModerationService.class);

    @Test
    void manualModeSendsNormalImageToPendingQueue() {
        when(moderationService.checkForReview("normal.png"))
                .thenReturn(new ModerationService.Result(0, List.of(), ModerationService.Action.APPROVE));
        MockImageModerationGateway gateway = new MockImageModerationGateway(moderationService);
        ReflectionTestUtils.setField(gateway, "mode", "manual");

        ImageModerationGateway.Result result = gateway.check(command("normal.png"));

        assertThat(result.action()).isEqualTo(ImageModerationGateway.Action.MANUAL_REVIEW);
    }

    @Test
    void keywordModeApprovesCleanImage() {
        when(moderationService.checkForReview("normal.png"))
                .thenReturn(new ModerationService.Result(0, List.of(), ModerationService.Action.APPROVE));
        MockImageModerationGateway gateway = new MockImageModerationGateway(moderationService);
        ReflectionTestUtils.setField(gateway, "mode", "keyword");

        assertThat(gateway.check(command("normal.png")).action())
                .isEqualTo(ImageModerationGateway.Action.APPROVE);
    }

    @Test
    void manualModeStillRejectsSensitiveImage() {
        when(moderationService.checkForReview("加微信.png"))
                .thenReturn(new ModerationService.Result(3, List.of("加微信"), ModerationService.Action.REJECT));
        MockImageModerationGateway gateway = new MockImageModerationGateway(moderationService);
        ReflectionTestUtils.setField(gateway, "mode", "manual");

        assertThat(gateway.check(command("加微信.png")).action())
                .isEqualTo(ImageModerationGateway.Action.REJECT);
    }

    private ImageModerationGateway.ImageCommand command(String filename) {
        return new ImageModerationGateway.ImageCommand(1L, filename, "image/png", 8, new byte[8]);
    }
}
