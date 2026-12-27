package com.campus.bookmarket.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campus.bookmarket.channel.moderation.ImageModerationGateway;
import com.campus.bookmarket.channel.storage.ObjectStorage;
import com.campus.bookmarket.common.BusinessException;
import com.campus.bookmarket.common.PageResult;
import com.campus.bookmarket.entity.ModerationAsset;
import com.campus.bookmarket.mapper.ModerationAssetMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

/**
 * 图片上传：按用途分目录（book/avatar/evidence），做扩展名、Content-Type、魔数与审核；
 * 售后/举报凭证落在 evidence 目录，由 SecureFileController 鉴权访问。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class FileStorageService {

    private static final Set<String> ALLOWED_EXT = Set.of("jpg", "jpeg", "png", "gif", "webp");
    private static final Set<String> ALLOWED_CONTENT_TYPE = Set.of(
            "image/jpeg", "image/png", "image/gif", "image/webp");
    private static final Set<String> SCENES = Set.of("book", "avatar", "after_sale", "report");

    private final org.springframework.beans.factory.ObjectProvider<ObjectStorage> objectStorageProvider;
    private final org.springframework.beans.factory.ObjectProvider<ImageModerationGateway> imageModerationProvider;
    private final ModerationAssetMapper assetMapper;

    private ObjectStorage storage() {
        ObjectStorage storage = objectStorageProvider.getIfAvailable();
        if (storage == null) {
            throw new BusinessException(503, "未配置对象存储适配器，请检查 STORAGE_PROVIDER 与 CHANNEL_MODE");
        }
        return storage;
    }

    @Value("${app.upload.max-size:10485760}")
    private long maxSize;

    @Value("${app.upload.evidence-max-size:5242880}")
    private long evidenceMaxSize;

    @Value("${app.upload.evidence-daily-limit:20}")
    private long evidenceDailyLimit;

    @Value("${app.upload.book-dir:book}")
    private String bookDir;

    @Value("${app.upload.avatar-dir:avatar}")
    private String avatarDir;

    @Value("${app.upload.evidence-dir:evidence}")
    private String evidenceDir;

    /** 未通过审核的公开图片临时目录：不在 /uploads 静态映射内，无法直接 URL 访问。 */
    @Value("${app.upload.private-dir:private}")
    private String privateDir;

    public String storeImage(MultipartFile file, Long userId, String scene) {
        String type = StringUtils.hasText(scene) ? scene : "book";
        if (!SCENES.contains(type)) {
            throw new BusinessException(400, "不支持的图片用途");
        }
        if (file == null || file.isEmpty()) {
            throw new BusinessException("请选择要上传的图片");
        }
        long limit = "after_sale".equals(type) || "report".equals(type) ? evidenceMaxSize : maxSize;
        if (file.getSize() > limit) {
            throw new BusinessException("图片大小超过限制");
        }
        if (("after_sale".equals(type) || "report".equals(type))) {
            long today = assetMapper.selectCount(new LambdaQueryWrapper<ModerationAsset>()
                    .eq(ModerationAsset::getUserId, userId)
                    .in(ModerationAsset::getScene, "after_sale", "report")
                    .ge(ModerationAsset::getCreatedAt, LocalDate.now().atStartOfDay()));
            if (today >= evidenceDailyLimit) {
                throw new BusinessException(429, "今日凭证上传次数已达上限");
            }
        }
        String original = StringUtils.cleanPath(
                file.getOriginalFilename() == null ? "unknown" : file.getOriginalFilename());
        String ext = original.contains(".")
                ? original.substring(original.lastIndexOf('.') + 1).toLowerCase(Locale.ROOT) : "";
        if (!ALLOWED_EXT.contains(ext)) {
            throw new BusinessException("仅支持 jpg/jpeg/png/gif/webp 格式的图片");
        }
        String contentType = file.getContentType() == null ? "" : file.getContentType().toLowerCase(Locale.ROOT);
        if (!ALLOWED_CONTENT_TYPE.contains(contentType)) {
            throw new BusinessException("文件类型校验失败：{0}", contentType);
        }
        byte[] bytes;
        try {
            bytes = file.getBytes();
        } catch (IOException e) {
            throw new BusinessException(500, "图片读取失败，请稍后重试");
        }
        if (!magicMatches(bytes, ext)) {
            throw new BusinessException("文件内容与扩展名不匹配，疑似非法文件");
        }
        // 图片审核走适配器：Mock 基于敏感词；真实环境替换为云内容安全服务。
        ImageModerationGateway gateway = imageModerationProvider.getIfAvailable();
        if (gateway == null) {
            throw new BusinessException(503, "未配置图片审核适配器，请检查 IMAGE_MODERATION_PROVIDER 与 CHANNEL_MODE");
        }
        ImageModerationGateway.Result moderation = gateway.check(
                new ImageModerationGateway.ImageCommand(userId, original, contentType, bytes.length, bytes));
        if (moderation.action() == ImageModerationGateway.Action.REJECT) {
            throw new BusinessException(400, "图片内容未通过审核，已被拦截");
        }
        String status = moderation.action() == ImageModerationGateway.Action.MANUAL_REVIEW ? "pending" : "approved";

        String dir = switch (type) {
            case "avatar" -> avatarDir;
            case "after_sale", "report" -> evidenceDir;
            default -> bookDir;
        };
        String dateDir = LocalDate.now().format(DateTimeFormatter.ofPattern("yyyyMMdd"));
        String name = UUID.randomUUID().toString().replace("-", "") + "." + ext;
        boolean gated = "after_sale".equals(type) || "report".equals(type);
        // 公开图片先落私有目录：审核通过后再转存到可公开访问的 key，pending/rejected 无法直接 URL 访问。
        String publicKey = dir + "/" + dateDir + "/" + name;
        String objectKey = gated ? publicKey : privateDir + "/" + publicKey;
        try (InputStream in = new ByteArrayInputStream(bytes)) {
            ObjectStorage.StoredObject stored = storage().put(objectKey, in, bytes.length, contentType);
            ModerationAsset asset = new ModerationAsset();
            asset.setUserId(userId);
            asset.setScene(type);
            asset.setUrl(storage().publicUrl(publicKey));
            asset.setObjectKey(stored.key());
            asset.setSha256(sha256(bytes));
            asset.setSize((long) bytes.length);
            asset.setContentType(contentType);
            asset.setStatus(status);
            asset.setReason(moderation.labels().isEmpty() ? null
                    : "命中敏感词 " + moderation.labels().size() + " 个");
            asset.setCreatedAt(LocalDateTime.now());
            assetMapper.insert(asset);
            if ("approved".equals(status) && !gated) {
                publish(asset);
            }
            log.info("image_uploaded scene={} userId={} key={} status={} size={}",
                    type, userId, asset.getObjectKey(), status, stored.size());
            return asset.getUrl();
        } catch (IOException e) {
            log.error("图片读取失败", e);
            throw new BusinessException(500, "图片保存失败，请稍后重试");
        }
    }

    /** 审核通过后把私有目录文件转存为公开 key，并同步更新资产记录。 */
    private void publish(ModerationAsset asset) {
        String key = asset.getObjectKey();
        if (!StringUtils.hasText(key) || !key.startsWith(privateDir + "/")) {
            return;
        }
        String publicKey = key.substring(privateDir.length() + 1);
        ObjectStorage storage = storage();
        try (InputStream in = storage.open(key)) {
            storage.put(publicKey, in, asset.getSize() == null ? 0 : asset.getSize(), asset.getContentType());
        } catch (IOException e) {
            throw new BusinessException(500, "图片转存公开目录失败，请稍后重试");
        }
        storage.delete(key);
        asset.setObjectKey(publicKey);
        assetMapper.update(null, new LambdaUpdateWrapper<ModerationAsset>()
                .eq(ModerationAsset::getId, asset.getId())
                .set(ModerationAsset::getObjectKey, publicKey));
    }

    public void requireApproved(Long userId, String url) {
        if (!StringUtils.hasText(url)) {
            return;
        }
        ModerationAsset asset = assetMapper.selectOne(new LambdaQueryWrapper<ModerationAsset>()
                .eq(ModerationAsset::getUrl, url).last("LIMIT 1"));
        if (asset == null) {
            throw new BusinessException(400, "图片未通过平台上传审核，请重新上传");
        }
        if (!asset.getUserId().equals(userId)) {
            throw new BusinessException(403, "不能使用他人上传的图片");
        }
        if (!"approved".equals(asset.getStatus())) {
            throw new BusinessException(400, "图片正在审核或已被拒绝，暂不能使用");
        }
    }

    /** 管理员图片审核队列：默认查看待人工放行的资产。 */
    public PageResult<ModerationAsset> adminPage(String status, int page, int size) {
        LambdaQueryWrapper<ModerationAsset> qw = new LambdaQueryWrapper<>();
        if (StringUtils.hasText(status) && !"all".equals(status)) {
            qw.eq(ModerationAsset::getStatus, status);
        }
        Page<ModerationAsset> p = assetMapper.selectPage(new Page<>(page, size),
                qw.orderByDesc(ModerationAsset::getId));
        return PageResult.of(p.getRecords(), p.getTotal(), page, size);
    }

    /** 管理员放行/拒绝图片；条件更新保证同一资产只处理一次。 */
    public void reviewAsset(Long adminId, Long assetId, String action, String note) {
        ModerationAsset asset = assetMapper.selectById(assetId);
        if (asset == null) {
            throw new BusinessException(404, "图片资产不存在");
        }
        if (!"pending".equals(asset.getStatus())) {
            throw new BusinessException(409, "该图片已审核，请勿重复操作");
        }
        String target = "approve".equals(action) ? "approved" : "rejected";
        int rows = assetMapper.update(null, new LambdaUpdateWrapper<ModerationAsset>()
                .eq(ModerationAsset::getId, assetId)
                .eq(ModerationAsset::getStatus, "pending")
                .set(ModerationAsset::getStatus, target)
                .set(ModerationAsset::getReviewedBy, adminId)
                .set(ModerationAsset::getReviewedAt, LocalDateTime.now())
                .set(ModerationAsset::getReason, StringUtils.hasText(note)
                        ? note.substring(0, Math.min(note.length(), 200)) : null));
        if (rows == 0) {
            throw new BusinessException(409, "该图片已被其他管理员处理");
        }
        if ("approved".equals(target)) {
            try {
                publish(asset);
            } catch (RuntimeException e) {
                assetMapper.update(null, new LambdaUpdateWrapper<ModerationAsset>()
                        .eq(ModerationAsset::getId, assetId)
                        .set(ModerationAsset::getStatus, "pending")
                        .set(ModerationAsset::getReason, "转存公开目录失败，请重试"));
                throw e;
            }
        } else {
            // 拒绝的图片直接删除物理文件，避免残留在任何可访问目录。
            deleteStoredFile(asset.getObjectKey());
            assetMapper.update(null, new LambdaUpdateWrapper<ModerationAsset>()
                    .eq(ModerationAsset::getId, assetId)
                    .set(ModerationAsset::getObjectKey, null));
        }
        log.info("moderation_asset_reviewed assetId={} adminId={} status={}", assetId, adminId, target);
    }

    /** 管理员预览审核图片：按 object_key 读取，未通过审核的文件不经公开 URL 暴露。 */
    public AssetContent readAsset(Long assetId) {
        ModerationAsset asset = assetMapper.selectById(assetId);
        if (asset == null) {
            throw new BusinessException(404, "图片资产不存在");
        }
        String key = StringUtils.hasText(asset.getObjectKey())
                ? asset.getObjectKey() : objectKeyOf(asset.getUrl());
        if (!StringUtils.hasText(key)) {
            throw new BusinessException(404, "图片文件不存在");
        }
        try (InputStream in = storage().open(key)) {
            return new AssetContent(in.readAllBytes(), asset.getContentType());
        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            throw new BusinessException(404, "图片文件不存在");
        }
    }

    public record AssetContent(byte[] bytes, String contentType) {
    }

    /** 注销时删除该用户全部上传文件与审核资产记录。 */
    public void deleteUserAssets(Long userId) {
        List<ModerationAsset> assets = assetMapper.selectList(new LambdaQueryWrapper<ModerationAsset>()
                .eq(ModerationAsset::getUserId, userId));
        for (ModerationAsset asset : assets) {
            deleteStoredFile(StringUtils.hasText(asset.getObjectKey())
                    ? asset.getObjectKey() : objectKeyOf(asset.getUrl()));
        }
        assetMapper.delete(new LambdaQueryWrapper<ModerationAsset>().eq(ModerationAsset::getUserId, userId));
    }

    /** 删除书籍图片等以 URL 引用的文件。 */
    public void deleteStoredFileByUrl(String url) {
        deleteStoredFile(objectKeyOf(url));
    }

    private void deleteStoredFile(String key) {
        if (!StringUtils.hasText(key)) {
            return;
        }
        ObjectStorage storage = objectStorageProvider.getIfAvailable();
        if (storage == null) {
            log.warn("对象存储未配置，跳过文件删除 key={}", key);
            return;
        }
        try {
            storage.delete(key);
        } catch (Exception e) {
            log.warn("删除上传文件失败 key={}", key, e);
        }
    }

    /** 从 /uploads/<key> 形式回推对象 key；外部域名 URL 无法回推时返回 null。 */
    public String objectKeyOf(String url) {
        if (!StringUtils.hasText(url)) {
            return null;
        }
        int idx = url.indexOf("/uploads/");
        if (idx < 0) {
            return null;
        }
        return url.substring(idx + "/uploads/".length());
    }

    private boolean magicMatches(byte[] head, String ext) {
        return switch (ext) {
            case "jpg", "jpeg" -> head.length >= 3
                    && (head[0] & 0xFF) == 0xFF && (head[1] & 0xFF) == 0xD8 && (head[2] & 0xFF) == 0xFF;
            case "png" -> head.length >= 8
                    && (head[0] & 0xFF) == 0x89 && head[1] == 'P' && head[2] == 'N' && head[3] == 'G';
            case "gif" -> head.length >= 6
                    && head[0] == 'G' && head[1] == 'I' && head[2] == 'F' && head[3] == '8';
            case "webp" -> head.length >= 12
                    && head[0] == 'R' && head[1] == 'I' && head[2] == 'F' && head[3] == 'F'
                    && head[8] == 'W' && head[9] == 'E' && head[10] == 'B' && head[11] == 'P';
            default -> false;
        };
    }

    private String sha256(byte[] bytes) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
        } catch (Exception e) {
            throw new IllegalStateException("SHA-256 不可用", e);
        }
    }
}
