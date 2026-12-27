-- 售后 / 退款 / 纠纷仲裁
CREATE TABLE `after_sale` (
  `id`                BIGINT        NOT NULL AUTO_INCREMENT,
  `after_sale_no`     VARCHAR(40)   NOT NULL,
  `order_id`          BIGINT        NOT NULL,
  `buyer_id`          BIGINT        NOT NULL,
  `seller_id`         BIGINT        NOT NULL,
  `type`              VARCHAR(20)   NOT NULL COMMENT 'refund_only/return_refund/dispute',
  `reason_code`       VARCHAR(30)   NOT NULL COMMENT 'not_received/damaged/description_mismatch/other',
  `description`       VARCHAR(1000) DEFAULT NULL,
  `evidence_json`     TEXT          COMMENT '举证图片/说明 JSON 数组',
  `amount`            DECIMAL(10,2) NOT NULL,
  `status`            VARCHAR(30)   NOT NULL DEFAULT 'applied'
                      COMMENT 'applied/seller_approved/seller_rejected/returning/returned/refunded/arbitrating/arbitrated/closed',
  `seller_reply`      VARCHAR(500)  DEFAULT NULL,
  `return_carrier`    VARCHAR(30)   DEFAULT NULL,
  `return_tracking_no` VARCHAR(64)  DEFAULT NULL,
  `refund_no`         VARCHAR(40)   DEFAULT NULL,
  `arbitrator_id`     BIGINT        DEFAULT NULL,
  `arbitrate_result`  VARCHAR(20)   DEFAULT NULL COMMENT 'refund/partial_refund/reject',
  `arbitrate_note`    VARCHAR(500)  DEFAULT NULL,
  `applied_at`        DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `seller_handled_at` DATETIME      DEFAULT NULL,
  `escalated_at`      DATETIME      DEFAULT NULL,
  `arbitrated_at`     DATETIME      DEFAULT NULL,
  `closed_at`         DATETIME      DEFAULT NULL,
  `version`           INT           NOT NULL DEFAULT 0,
  `created_at`        DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at`        DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_after_sale_no` (`after_sale_no`),
  KEY `idx_order` (`order_id`),
  KEY `idx_buyer` (`buyer_id`, `status`),
  KEY `idx_seller` (`seller_id`, `status`),
  KEY `idx_status_created` (`status`, `created_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='售后单';

CREATE TABLE `after_sale_event` (
  `id`            BIGINT       NOT NULL AUTO_INCREMENT,
  `after_sale_id` BIGINT       NOT NULL,
  `actor_id`      BIGINT       DEFAULT NULL,
  `actor_role`    VARCHAR(20)  NOT NULL COMMENT 'buyer/seller/admin/system',
  `action`        VARCHAR(30)  NOT NULL,
  `content`       VARCHAR(1000) DEFAULT NULL,
  `created_at`    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_after_sale` (`after_sale_id`, `id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='售后流转日志';
