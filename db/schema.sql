-- =====================================================================
-- 校园二手书籍交易交流平台  数据库初始化脚本
-- MySQL 8.0  /  utf8mb4_unicode_ci
-- 共 16 张业务表
-- 执行方式: mysql -uroot -p < schema.sql
-- =====================================================================
DROP DATABASE IF EXISTS bookmarket;
CREATE DATABASE bookmarket DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
USE bookmarket;

SET NAMES utf8mb4;
SET FOREIGN_KEY_CHECKS = 0;

-- 1. 用户表
CREATE TABLE `user` (
  `id`            BIGINT       NOT NULL AUTO_INCREMENT COMMENT '用户ID',
  `username`      VARCHAR(50)  NOT NULL COMMENT '用户名',
  `password`      VARCHAR(100) NOT NULL COMMENT 'BCrypt密码',
  `nickname`      VARCHAR(50)  DEFAULT NULL COMMENT '昵称',
  `avatar`        VARCHAR(255) DEFAULT NULL COMMENT '头像',
  `phone`         VARCHAR(20)  DEFAULT NULL COMMENT '手机号',
  `email`         VARCHAR(100) DEFAULT NULL COMMENT '邮箱',
  `role`          VARCHAR(20)  NOT NULL DEFAULT 'USER' COMMENT '角色 USER/ADMIN',
  `credit_score`  INT          NOT NULL DEFAULT 60 COMMENT '信用分0-100',
  `status`        TINYINT      NOT NULL DEFAULT 1 COMMENT '1正常 0禁用',
  `real_name`     VARCHAR(50)  DEFAULT NULL COMMENT '实名信息',
  `token_version` INT          NOT NULL DEFAULT 0 COMMENT 'JWT令牌版本',
  `created_at`    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at`    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  `deleted`       TINYINT      NOT NULL DEFAULT 0 COMMENT '逻辑删除',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_username` (`username`),
  KEY `idx_phone` (`phone`),
  KEY `idx_credit` (`credit_score`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='用户表';

-- 2. 书籍分类表（两级树）
CREATE TABLE `book_category` (
  `id`         INT          NOT NULL AUTO_INCREMENT,
  `name`       VARCHAR(50)  NOT NULL COMMENT '分类名',
  `parent_id`  INT          NOT NULL DEFAULT 0 COMMENT '父分类，0为一级',
  `sort`       INT          NOT NULL DEFAULT 0,
  `icon`       VARCHAR(50)  DEFAULT NULL,
  `status`     TINYINT      NOT NULL DEFAULT 1,
  `created_at` DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at` DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_parent` (`parent_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='书籍分类表';

-- 3. 书籍表
CREATE TABLE `book` (
  `id`              BIGINT        NOT NULL AUTO_INCREMENT,
  `title`           VARCHAR(200)  NOT NULL COMMENT '书名',
  `author`          VARCHAR(100)  DEFAULT NULL,
  `isbn`            VARCHAR(20)   DEFAULT NULL,
  `publisher`       VARCHAR(100)  DEFAULT NULL,
  `major`           VARCHAR(50)   DEFAULT NULL COMMENT '所属专业',
  `course`          VARCHAR(100)  DEFAULT NULL COMMENT '对应课程',
  `original_price`  DECIMAL(10,2) DEFAULT NULL COMMENT '原价',
  `price`           DECIMAL(10,2) NOT NULL COMMENT '售价',
  `condition_level` TINYINT       NOT NULL COMMENT '成色1-5级',
  `category_id`     INT           NOT NULL COMMENT '二级分类ID',
  `description`     TEXT          COMMENT '描述',
  `cover_image`     VARCHAR(255)  DEFAULT NULL,
  `seller_id`       BIGINT        NOT NULL,
  `status`          VARCHAR(20)   NOT NULL DEFAULT 'pending' COMMENT 'pending/approved/rejected/off_shelf/sold',
  `reject_reason`   VARCHAR(255)  DEFAULT NULL,
  `view_count`      INT           NOT NULL DEFAULT 0,
  `version`         INT           NOT NULL DEFAULT 0 COMMENT '乐观锁',
  `created_at`      DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at`      DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  `deleted`         TINYINT       NOT NULL DEFAULT 0,
  PRIMARY KEY (`id`),
  KEY `idx_title` (`title`),
  KEY `idx_seller` (`seller_id`),
  KEY `idx_category` (`category_id`),
  KEY `idx_status` (`status`),
  KEY `idx_isbn` (`isbn`),
  KEY `idx_major_course` (`major`,`course`),
  KEY `idx_status_created` (`status`,`created_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='书籍表';

-- 4. 书籍图片表
CREATE TABLE `book_image` (
  `id`         BIGINT       NOT NULL AUTO_INCREMENT,
  `book_id`    BIGINT       NOT NULL,
  `url`        VARCHAR(255) NOT NULL,
  `sort`       INT          NOT NULL DEFAULT 0,
  `created_at` DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_book` (`book_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='书籍图片表';

-- 5. 购物车表
CREATE TABLE `cart` (
  `id`         BIGINT   NOT NULL AUTO_INCREMENT,
  `user_id`    BIGINT   NOT NULL,
  `book_id`    BIGINT   NOT NULL,
  `selected`   TINYINT  NOT NULL DEFAULT 1,
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_user_book` (`user_id`,`book_id`),
  KEY `idx_book` (`book_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='购物车表';

-- 6. 收藏表
CREATE TABLE `favorite` (
  `id`         BIGINT   NOT NULL AUTO_INCREMENT,
  `user_id`    BIGINT   NOT NULL,
  `book_id`    BIGINT   NOT NULL,
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_user_book` (`user_id`,`book_id`),
  KEY `idx_book` (`book_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='收藏表';

-- 7. 订单表
CREATE TABLE `orders` (
  `id`            BIGINT        NOT NULL AUTO_INCREMENT,
  `order_no`      VARCHAR(32)   NOT NULL COMMENT '订单号',
  `buyer_id`      BIGINT        NOT NULL,
  `seller_id`     BIGINT        NOT NULL,
  `book_id`       BIGINT        NOT NULL,
  `book_title`    VARCHAR(200)  NOT NULL,
  `cover_image`   VARCHAR(255)  DEFAULT NULL,
  `amount`        DECIMAL(10,2) NOT NULL,
  `status`        VARCHAR(20)   NOT NULL DEFAULT 'pending' COMMENT 'pending/paid/shipped/received/completed/cancelled',
  `remark`        VARCHAR(200)  DEFAULT NULL,
  `pay_time`      DATETIME      DEFAULT NULL,
  `ship_time`     DATETIME      DEFAULT NULL,
  `receive_time`  DATETIME      DEFAULT NULL,
  `complete_time` DATETIME      DEFAULT NULL,
  `cancel_time`   DATETIME      DEFAULT NULL,
  `cancel_reason` VARCHAR(255)  DEFAULT NULL,
  `version`       INT           NOT NULL DEFAULT 0,
  `created_at`    DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at`    DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_order_no` (`order_no`),
  KEY `idx_buyer` (`buyer_id`,`status`),
  KEY `idx_seller` (`seller_id`,`status`),
  KEY `idx_book` (`book_id`),
  KEY `idx_status_created` (`status`,`created_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='订单表';

-- 8. 聊天消息表
CREATE TABLE `message` (
  `id`         BIGINT   NOT NULL AUTO_INCREMENT,
  `from_id`    BIGINT   NOT NULL,
  `to_id`      BIGINT   NOT NULL,
  `content`    VARCHAR(2000) NOT NULL,
  `is_read`    TINYINT  NOT NULL DEFAULT 0,
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_to_read` (`to_id`,`is_read`),
  KEY `idx_dialog` (`from_id`,`to_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='聊天消息表';

-- 9. 评价表
CREATE TABLE `review` (
  `id`           BIGINT   NOT NULL AUTO_INCREMENT,
  `order_id`     BIGINT   NOT NULL,
  `from_user_id` BIGINT   NOT NULL,
  `to_user_id`   BIGINT   NOT NULL,
  `rating`       TINYINT  NOT NULL COMMENT '1-5星',
  `content`      VARCHAR(500) DEFAULT NULL,
  `created_at`   DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_order_from` (`order_id`,`from_user_id`),
  KEY `idx_to_user` (`to_user_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='评价表';

-- 10. 公告表
CREATE TABLE `announcement` (
  `id`           BIGINT       NOT NULL AUTO_INCREMENT,
  `title`        VARCHAR(200) NOT NULL,
  `content`      TEXT         NOT NULL,
  `type`         VARCHAR(20)  NOT NULL DEFAULT 'normal' COMMENT 'normal/popup/scroll',
  `status`       TINYINT      NOT NULL DEFAULT 1,
  `publish_time` DATETIME     DEFAULT CURRENT_TIMESTAMP,
  `created_at`   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at`   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_type_status` (`type`,`status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='公告表';

-- 11. 反馈表
CREATE TABLE `feedback` (
  `id`         BIGINT       NOT NULL AUTO_INCREMENT,
  `user_id`    BIGINT       NOT NULL,
  `type`       VARCHAR(30)  NOT NULL,
  `content`    VARCHAR(1000) NOT NULL,
  `contact`    VARCHAR(100) DEFAULT NULL,
  `status`     VARCHAR(20)  NOT NULL DEFAULT 'pending' COMMENT 'pending/processed',
  `reply`      VARCHAR(500) DEFAULT NULL,
  `created_at` DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at` DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_user` (`user_id`),
  KEY `idx_status` (`status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='反馈表';

-- 12. 通知表
CREATE TABLE `notification` (
  `id`         BIGINT       NOT NULL AUTO_INCREMENT,
  `user_id`    BIGINT       NOT NULL,
  `title`      VARCHAR(200) NOT NULL,
  `content`    VARCHAR(500) NOT NULL,
  `type`       VARCHAR(30)  NOT NULL DEFAULT 'system',
  `biz_id`     BIGINT       DEFAULT NULL,
  `is_read`    TINYINT      NOT NULL DEFAULT 0,
  `created_at` DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_user_read` (`user_id`,`is_read`),
  KEY `idx_user_created` (`user_id`,`created_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='通知表';

-- 13. 审计日志表
CREATE TABLE `audit_log` (
  `id`          BIGINT       NOT NULL AUTO_INCREMENT,
  `admin_id`    BIGINT       NOT NULL,
  `action`      VARCHAR(50)  NOT NULL,
  `target_type` VARCHAR(50)  DEFAULT NULL,
  `target_id`   BIGINT       DEFAULT NULL,
  `detail`      VARCHAR(500) DEFAULT NULL,
  `ip`          VARCHAR(64)  DEFAULT NULL,
  `created_at`  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_admin` (`admin_id`),
  KEY `idx_action` (`action`),
  KEY `idx_created` (`created_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='审计日志表';

-- 14. 收货地址表
CREATE TABLE `address` (
  `id`         BIGINT       NOT NULL AUTO_INCREMENT,
  `user_id`    BIGINT       NOT NULL,
  `receiver`   VARCHAR(50)  NOT NULL,
  `phone`      VARCHAR(20)  NOT NULL,
  `region`     VARCHAR(100) NOT NULL,
  `detail`     VARCHAR(200) NOT NULL,
  `is_default` TINYINT      NOT NULL DEFAULT 0,
  `created_at` DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at` DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_user` (`user_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='收货地址表';

-- 15. 登录日志表
CREATE TABLE `login_log` (
  `id`         BIGINT      NOT NULL AUTO_INCREMENT,
  `username`   VARCHAR(50) NOT NULL,
  `ip`         VARCHAR(64) DEFAULT NULL,
  `success`    TINYINT     NOT NULL,
  `message`    VARCHAR(100) DEFAULT NULL,
  `created_at` DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_username_time` (`username`,`created_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='登录日志表';

-- 16. 浏览记录表
CREATE TABLE `book_view_log` (
  `id`         BIGINT   NOT NULL AUTO_INCREMENT,
  `user_id`    BIGINT   DEFAULT NULL,
  `book_id`    BIGINT   NOT NULL,
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_user_time` (`user_id`,`created_at`),
  KEY `idx_book` (`book_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='书籍浏览记录表';

SET FOREIGN_KEY_CHECKS = 1;
