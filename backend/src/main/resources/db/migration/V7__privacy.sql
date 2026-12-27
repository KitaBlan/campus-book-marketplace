-- 隐私：同意记录、导出/注销申请
CREATE TABLE `user_consent` (
  `id`             BIGINT       NOT NULL AUTO_INCREMENT,
  `user_id`        BIGINT       NOT NULL,
  `policy_type`    VARCHAR(30)  NOT NULL COMMENT 'terms/privacy/marketing',
  `policy_version` VARCHAR(20)  NOT NULL,
  `action`         VARCHAR(20)  NOT NULL COMMENT 'accept/withdraw',
  `ip`             VARCHAR(64)  DEFAULT NULL,
  `user_agent`     VARCHAR(255) DEFAULT NULL,
  `created_at`     DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_user_policy` (`user_id`, `policy_type`, `created_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='用户同意记录';

CREATE TABLE `privacy_request` (
  `id`           BIGINT       NOT NULL AUTO_INCREMENT,
  `user_id`      BIGINT       NOT NULL,
  `type`         VARCHAR(20)  NOT NULL COMMENT 'export/delete',
  `status`       VARCHAR(20)  NOT NULL DEFAULT 'completed' COMMENT 'pending/completed/rejected',
  `detail`       VARCHAR(500) DEFAULT NULL,
  `created_at`   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `processed_at` DATETIME     DEFAULT NULL,
  PRIMARY KEY (`id`),
  KEY `idx_user_type` (`user_id`, `type`),
  KEY `idx_created` (`created_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='隐私请求（导出/注销）';

ALTER TABLE `user`
  ADD COLUMN `deleted_at` DATETIME DEFAULT NULL COMMENT '注销时间' AFTER `deleted`;
