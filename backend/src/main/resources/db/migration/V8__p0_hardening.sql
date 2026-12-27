-- P0 加固：配置/支付/退款/订单/身份/隐私/审核所需的结构变更。
-- 不修改 V1-V7 历史迁移；本文件只做增量变更。

-- 手机号唯一：先清理空串与重复值，再建唯一索引（NULL 允许多行）。
UPDATE `user` SET `phone` = NULL WHERE `phone` = '';
UPDATE `user` u
JOIN (
  SELECT `phone`, MIN(`id`) AS keep_id
  FROM `user`
  WHERE `phone` IS NOT NULL
  GROUP BY `phone`
  HAVING COUNT(*) > 1
) d ON u.`phone` = d.`phone` AND u.`id` <> d.`keep_id`
SET u.`phone` = NULL;

ALTER TABLE `user`
  ADD COLUMN `privacy_consent_version` VARCHAR(20) DEFAULT NULL COMMENT '最近一次接受隐私政策版本' AFTER `real_name_verified_at`,
  ADD COLUMN `terms_consent_version`   VARCHAR(20) DEFAULT NULL COMMENT '最近一次接受服务条款版本' AFTER `privacy_consent_version`,
  ADD COLUMN `avatar_moderation_status` VARCHAR(20) NOT NULL DEFAULT 'approved'
      COMMENT 'approved/pending/rejected' AFTER `avatar`,
  ADD UNIQUE KEY `uk_phone` (`phone`);

UPDATE `user` u
SET u.`privacy_consent_version` = (
      SELECT c.`policy_version` FROM `user_consent` c
      WHERE c.`user_id` = u.`id` AND c.`policy_type` = 'privacy' AND c.`action` = 'accept'
      ORDER BY c.`id` DESC LIMIT 1
    ),
    u.`terms_consent_version` = (
      SELECT c.`policy_version` FROM `user_consent` c
      WHERE c.`user_id` = u.`id` AND c.`policy_type` = 'terms' AND c.`action` = 'accept'
      ORDER BY c.`id` DESC LIMIT 1
    );

-- 支付回调幂等：渠道交易号全局唯一。
ALTER TABLE `payment_order`
  ADD UNIQUE KEY `uk_provider_trade_no` (`provider_trade_no`);

-- 退款并发：同一支付单 + 同一售后单只允许一条退款记录；失败重试/补偿字段。
ALTER TABLE `refund_order`
  ADD COLUMN `retry_count`   INT      NOT NULL DEFAULT 0 AFTER `fail_reason`,
  ADD COLUMN `next_retry_at` DATETIME DEFAULT NULL AFTER `retry_count`,
  ADD UNIQUE KEY `uk_payment_after_sale` (`payment_id`, `after_sale_id`),
  ADD KEY `idx_status_retry` (`status`, `next_retry_at`);

-- 书籍/售后审核结果留痕。
ALTER TABLE `book`
  ADD COLUMN `moderation_level` TINYINT      NOT NULL DEFAULT 0 AFTER `reject_reason`,
  ADD COLUMN `moderation_note`  VARCHAR(200) DEFAULT NULL AFTER `moderation_level`;

ALTER TABLE `after_sale`
  ADD COLUMN `moderation_level` TINYINT      NOT NULL DEFAULT 0 AFTER `arbitrate_note`,
  ADD COLUMN `moderation_note`  VARCHAR(200) DEFAULT NULL AFTER `moderation_level`;

-- 身份证号改为 HMAC-SHA256 + 服务端 salt；历史 SHA-256 列保留但不再用于新数据。
ALTER TABLE `real_name_verification`
  ADD COLUMN `id_no_hmac` CHAR(64) DEFAULT NULL COMMENT 'HMAC-SHA256(salt, 身份证号)' AFTER `id_no_hash`,
  ADD KEY `idx_id_no_hmac` (`id_no_hmac`);

-- 图片上传审核留痕，头像/书籍图片必须来自已审核资产。
CREATE TABLE `moderation_asset` (
  `id`           BIGINT       NOT NULL AUTO_INCREMENT,
  `user_id`      BIGINT       NOT NULL,
  `scene`        VARCHAR(30)  NOT NULL DEFAULT 'book' COMMENT 'book/avatar/after_sale/report',
  `url`          VARCHAR(255) NOT NULL,
  `sha256`       CHAR(64)     NOT NULL,
  `size`         BIGINT       NOT NULL DEFAULT 0,
  `content_type` VARCHAR(50)  DEFAULT NULL,
  `status`       VARCHAR(20)  NOT NULL DEFAULT 'approved' COMMENT 'approved/pending/rejected',
  `reason`       VARCHAR(200) DEFAULT NULL,
  `created_at`   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_url` (`url`),
  KEY `idx_user` (`user_id`, `created_at`),
  KEY `idx_sha256` (`sha256`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='图片内容审核资产';

-- 异步导出：请求负载、有效期、失败原因。
ALTER TABLE `privacy_request`
  MODIFY COLUMN `status` VARCHAR(20) NOT NULL DEFAULT 'pending'
      COMMENT 'pending/processing/completed/failed/expired',
  ADD COLUMN `request_no`     VARCHAR(40) DEFAULT NULL AFTER `id`,
  ADD COLUMN `payload`        LONGTEXT    DEFAULT NULL COMMENT '导出 JSON，仅本人在有效期内下载',
  ADD COLUMN `expires_at`     DATETIME    DEFAULT NULL,
  ADD COLUMN `error_message`  VARCHAR(500) DEFAULT NULL,
  ADD COLUMN `updated_at`     DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  ADD UNIQUE KEY `uk_request_no` (`request_no`),
  ADD KEY `idx_user_type_created` (`user_id`, `type`, `created_at`);

UPDATE `privacy_request` SET `request_no` = CONCAT('PR', LPAD(`id`, 12, '0')) WHERE `request_no` IS NULL;

-- 登录日志关联用户，注销时可按用户清理；历史数据按用户名回填。
ALTER TABLE `login_log`
  ADD COLUMN `user_id` BIGINT DEFAULT NULL AFTER `username`,
  ADD KEY `idx_user_time` (`user_id`, `created_at`);

UPDATE `login_log` l
JOIN `user` u ON l.`username` = u.`username`
SET l.`user_id` = u.`id`
WHERE l.`user_id` IS NULL;

-- 审计日志区分管理员操作与用户自助操作（注销）。
ALTER TABLE `audit_log`
  ADD COLUMN `actor_type` VARCHAR(20) NOT NULL DEFAULT 'admin' COMMENT 'admin/user/system' AFTER `admin_id`;

-- 隐私同意按版本判断，补充查询索引。
ALTER TABLE `user_consent`
  ADD KEY `idx_user_policy_version` (`user_id`, `policy_type`, `policy_version`, `id`);
