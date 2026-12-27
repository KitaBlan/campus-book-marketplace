package com.campus.bookmarket;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.campus.bookmarket.entity.ModerationAsset;
import com.campus.bookmarket.entity.User;
import com.campus.bookmarket.mapper.ModerationAssetMapper;
import com.campus.bookmarket.service.FileStorageService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockMultipartFile;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;

/** 阶段四：待审核/被拒绝图片必须落在私有目录，批准后才转存到公开目录。 */
@SpringBootTest(properties = "app.channel.moderation.mock.mode=manual")
class ModerationPrivateStorageTest extends IntegrationTestSupport {

    @Autowired
    private FileStorageService fileStorageService;
    @Autowired
    private ModerationAssetMapper assetMapper;

    private final Path uploadRoot = Path.of(System.getProperty("java.io.tmpdir"), "bookmarket-test-uploads");

    @Test
    void pendingImageStaysPrivateUntilApproved() {
        User user = newUser("USER");
        String url = upload(user);

        ModerationAsset pending = assetOf(url);
        assertThat(pending.getStatus()).isEqualTo("pending");
        assertThat(pending.getObjectKey()).startsWith("private/");
        assertThat(Files.exists(uploadRoot.resolve(pending.getObjectKey()))).isTrue();
        // 未审核文件不能在公开静态路径访问。
        assertThat(Files.exists(uploadRoot.resolve(url.substring("/uploads/".length())))).isFalse();

        fileStorageService.reviewAsset(1L, pending.getId(), "approve", "");

        ModerationAsset approved = assetMapper.selectById(pending.getId());
        assertThat(approved.getStatus()).isEqualTo("approved");
        assertThat(approved.getObjectKey()).doesNotStartWith("private/");
        assertThat(Files.exists(uploadRoot.resolve(approved.getObjectKey()))).isTrue();
        assertThat(Files.exists(uploadRoot.resolve("private/" + approved.getObjectKey()))).isFalse();
    }

    @Test
    void rejectedImageFileIsDeleted() {
        User user = newUser("USER");
        String url = upload(user);
        ModerationAsset pending = assetOf(url);
        Path privateFile = uploadRoot.resolve(pending.getObjectKey());
        assertThat(Files.exists(privateFile)).isTrue();

        fileStorageService.reviewAsset(1L, pending.getId(), "reject", "不合规");

        ModerationAsset rejected = assetMapper.selectById(pending.getId());
        assertThat(rejected.getStatus()).isEqualTo("rejected");
        assertThat(rejected.getObjectKey()).isNull();
        assertThat(Files.exists(privateFile)).isFalse();
    }

    private String upload(User user) {
        byte[] png = new byte[]{(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A};
        MockMultipartFile file = new MockMultipartFile("file", "cover.png", "image/png", png);
        return fileStorageService.storeImage(file, user.getId(), "book");
    }

    private ModerationAsset assetOf(String url) {
        return assetMapper.selectOne(new LambdaQueryWrapper<ModerationAsset>()
                .eq(ModerationAsset::getUrl, url).last("LIMIT 1"));
    }
}
