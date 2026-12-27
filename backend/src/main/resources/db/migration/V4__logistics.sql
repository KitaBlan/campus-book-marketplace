-- 物流发货与轨迹
CREATE TABLE `shipment` (
  `id`            BIGINT       NOT NULL AUTO_INCREMENT,
  `order_id`      BIGINT       NOT NULL,
  `carrier_code`  VARCHAR(30)  NOT NULL COMMENT 'mock/sf/yt/jd/zto',
  `carrier_name`  VARCHAR(50)  NOT NULL,
  `tracking_no`   VARCHAR(64)  NOT NULL,
  `status`        VARCHAR(20)  NOT NULL DEFAULT 'created' COMMENT 'created/picked_up/in_transit/delivered/exception',
  `shipped_at`    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `delivered_at`  DATETIME     DEFAULT NULL,
  `last_sync_at`  DATETIME     DEFAULT NULL,
  `created_at`    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at`    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_order` (`order_id`),
  UNIQUE KEY `uk_carrier_tracking` (`carrier_code`, `tracking_no`),
  KEY `idx_tracking_no` (`tracking_no`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='发货单';

CREATE TABLE `shipment_track` (
  `id`          BIGINT       NOT NULL AUTO_INCREMENT,
  `shipment_id` BIGINT       NOT NULL,
  `status`      VARCHAR(20)  NOT NULL,
  `description` VARCHAR(200) NOT NULL,
  `location`    VARCHAR(100) DEFAULT NULL,
  `occurred_at` DATETIME     NOT NULL,
  `created_at`  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_shipment_status_time` (`shipment_id`, `status`, `occurred_at`),
  KEY `idx_shipment` (`shipment_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='物流轨迹';
