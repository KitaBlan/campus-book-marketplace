-- P0 阶段二：图片审核放行留痕、实名 HMAC 唯一约束与历史强制重认证。
-- 不修改 V1-V10 历史迁移；本文件只做增量变更。

-- 图片审核：记录对象存储 key（注销时删文件）与管理员放行结果。
ALTER TABLE `moderation_asset`
  ADD COLUMN `object_key`  VARCHAR(255) DEFAULT NULL COMMENT '对象存储 key，用于注销删除文件' AFTER `url`,
  ADD COLUMN `reviewed_by` BIGINT       DEFAULT NULL COMMENT '放行/拒绝的管理员ID' AFTER `status`,
  ADD COLUMN `reviewed_at` DATETIME     DEFAULT NULL COMMENT '审核时间' AFTER `reviewed_by`,
  ADD KEY `idx_status_created` (`status`, `created_at`);

-- 历史数据尽量回填 object_key：URL 约定为 <public-base-url>/<key>，默认即 /uploads/<key>。
UPDATE `moderation_asset`
SET `object_key` = SUBSTRING(`url`, LENGTH('/uploads/') + 1)
WHERE `object_key` IS NULL
  AND `url` LIKE '/uploads/%';

-- 实名历史缺少 HMAC：无法反推明文，强制用户重新认证，避免无盐 SHA-256 继续被当作有效凭据。
UPDATE `real_name_verification`
SET `status` = 'reverify_required',
    `id_no_hmac` = NULL
WHERE `status` = 'verified'
  AND (`id_no_hmac` IS NULL OR `id_no_hmac` = '');

UPDATE `user` u
JOIN (
  SELECT r.`user_id`
  FROM `real_name_verification` r
  JOIN (
    SELECT `user_id`, MAX(`id`) AS max_id
    FROM `real_name_verification`
    GROUP BY `user_id`
  ) latest ON latest.`user_id` = r.`user_id` AND latest.`max_id` = r.`id`
  WHERE r.`status` = 'reverify_required'
) t ON t.`user_id` = u.`id`
SET u.`real_name_status` = 'unverified',
    u.`real_name_verified_at` = NULL,
    u.`real_name` = NULL;

-- 重复 HMAC 去重：只保留最早一条，其余置空并标记待重新认证，然后建唯一索引。
UPDATE `real_name_verification` r
JOIN (
  SELECT `id_no_hmac`, MIN(`id`) AS keep_id
  FROM `real_name_verification`
  WHERE `id_no_hmac` IS NOT NULL
  GROUP BY `id_no_hmac`
  HAVING COUNT(*) > 1
) d ON r.`id_no_hmac` = d.`id_no_hmac` AND r.`id` <> d.`keep_id`
SET r.`id_no_hmac` = NULL,
    r.`status` = 'reverify_required';

ALTER TABLE `real_name_verification`
  ADD UNIQUE KEY `uk_id_no_hmac` (`id_no_hmac`);
