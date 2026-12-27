-- 短信验证码与实名认证
CREATE TABLE `sms_code` (
  `id`         BIGINT      NOT NULL AUTO_INCREMENT,
  `phone`      VARCHAR(20) NOT NULL,
  `scene`      VARCHAR(30) NOT NULL COMMENT 'register/login/realname/reset',
  `code_hash`  VARCHAR(64) NOT NULL COMMENT '验证码 SHA-256，不落明文',
  `expires_at` DATETIME    NOT NULL,
  `used`       TINYINT     NOT NULL DEFAULT 0,
  `attempts`   INT         NOT NULL DEFAULT 0,
  `request_ip` VARCHAR(64) DEFAULT NULL,
  `created_at` DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_phone_scene` (`phone`, `scene`, `created_at`),
  KEY `idx_expires` (`expires_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='短信验证码';

CREATE TABLE `real_name_verification` (
  `id`               BIGINT       NOT NULL AUTO_INCREMENT,
  `user_id`          BIGINT       NOT NULL,
  `real_name`        VARCHAR(50)  NOT NULL,
  `id_no_masked`     VARCHAR(30)  NOT NULL COMMENT '脱敏身份证号',
  `id_no_hash`       CHAR(64)     NOT NULL COMMENT '身份证号 SHA-256，用于去重',
  `status`           VARCHAR(20)  NOT NULL DEFAULT 'pending' COMMENT 'pending/verified/rejected',
  `channel`          VARCHAR(20)  NOT NULL DEFAULT 'mock',
  `provider_ref_no`  VARCHAR(64)  DEFAULT NULL,
  `reject_reason`    VARCHAR(200) DEFAULT NULL,
  `verified_at`      DATETIME     DEFAULT NULL,
  `created_at`       DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at`       DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_user` (`user_id`, `status`),
  KEY `idx_id_no_hash` (`id_no_hash`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='实名认证记录';

ALTER TABLE `user`
  ADD COLUMN `real_name_status`    VARCHAR(20) NOT NULL DEFAULT 'unverified'
      COMMENT 'unverified/pending/verified/rejected' AFTER `real_name`,
  ADD COLUMN `real_name_verified_at` DATETIME DEFAULT NULL AFTER `real_name_status`;
