-- 评价/聊天内容审核、举报与申诉
ALTER TABLE `review`
  ADD COLUMN `status` VARCHAR(20) NOT NULL DEFAULT 'approved'
      COMMENT 'pending/approved/rejected' AFTER `content`,
  ADD COLUMN `moderation_note` VARCHAR(200) DEFAULT NULL AFTER `status`,
  ADD COLUMN `moderated_at` DATETIME DEFAULT NULL AFTER `moderation_note`,
  ADD KEY `idx_to_user_status` (`to_user_id`, `status`);

ALTER TABLE `message`
  ADD COLUMN `status` VARCHAR(20) NOT NULL DEFAULT 'approved'
      COMMENT 'approved/rejected/censored' AFTER `content`,
  ADD KEY `idx_status` (`status`);

CREATE TABLE `sensitive_word` (
  `id`         BIGINT      NOT NULL AUTO_INCREMENT,
  `word`       VARCHAR(50) NOT NULL,
  `level`      TINYINT     NOT NULL DEFAULT 1 COMMENT '1低 2中 3高',
  `category`   VARCHAR(30) NOT NULL DEFAULT 'general',
  `enabled`    TINYINT     NOT NULL DEFAULT 1,
  `created_at` DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_word` (`word`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='敏感词库';

CREATE TABLE `content_report` (
  `id`          BIGINT       NOT NULL AUTO_INCREMENT,
  `reporter_id` BIGINT       NOT NULL,
  `target_type` VARCHAR(20)  NOT NULL COMMENT 'book/review/message/user',
  `target_id`   BIGINT       NOT NULL,
  `reason_code` VARCHAR(30)  NOT NULL COMMENT 'spam/fraud/abuse/porn/illegal/other',
  `description` VARCHAR(500) DEFAULT NULL,
  `evidence_json` TEXT       COMMENT '截图等证据 JSON',
  `status`      VARCHAR(20)  NOT NULL DEFAULT 'pending' COMMENT 'pending/accepted/rejected',
  `handler_id`  BIGINT       DEFAULT NULL,
  `handle_note` VARCHAR(500) DEFAULT NULL,
  `handled_at`  DATETIME     DEFAULT NULL,
  `created_at`  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at`  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_target` (`target_type`, `target_id`),
  KEY `idx_status_created` (`status`, `created_at`),
  KEY `idx_reporter` (`reporter_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='内容举报';

CREATE TABLE `content_appeal` (
  `id`          BIGINT       NOT NULL AUTO_INCREMENT,
  `user_id`     BIGINT       NOT NULL,
  `target_type` VARCHAR(20)  NOT NULL COMMENT 'book/review/message/user',
  `target_id`   BIGINT       NOT NULL,
  `reason`      VARCHAR(500) NOT NULL,
  `status`      VARCHAR(20)  NOT NULL DEFAULT 'pending' COMMENT 'pending/accepted/rejected',
  `handler_id`  BIGINT       DEFAULT NULL,
  `handle_note` VARCHAR(500) DEFAULT NULL,
  `handled_at`  DATETIME     DEFAULT NULL,
  `created_at`  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at`  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_target` (`target_type`, `target_id`),
  KEY `idx_user` (`user_id`),
  KEY `idx_status_created` (`status`, `created_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='处罚申诉';

INSERT INTO `sensitive_word` (`word`, `level`, `category`) VALUES
  ('代写论文', 3, 'academic'),
  ('代考', 3, 'academic'),
  ('刷单', 3, 'fraud'),
  ('高利贷', 3, 'illegal'),
  ('赌博', 3, 'illegal'),
  ('毒品', 3, 'illegal'),
  ('色情', 3, 'porn'),
  ('加微信转账', 2, 'fraud'),
  ('私下转账', 2, 'fraud'),
  ('先付款后发货', 2, 'fraud'),
  ('包过', 2, 'academic'),
  ('傻逼', 3, 'abuse'),
  ('操你', 3, 'abuse'),
  ('垃圾平台', 1, 'abuse');
