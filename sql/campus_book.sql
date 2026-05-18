-- ============================================
-- 校园二手书籍交易交流平台 数据库初始化脚本
-- Database: campus_book
-- ============================================

CREATE DATABASE IF NOT EXISTS campus_book DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
USE campus_book;

-- 用户表
DROP TABLE IF EXISTS `user`;
CREATE TABLE `user` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '用户ID',
  `username` VARCHAR(50) NOT NULL COMMENT '用户名',
  `password` VARCHAR(255) NOT NULL COMMENT '密码(BCrypt加密)',
  `nickname` VARCHAR(50) DEFAULT NULL COMMENT '昵称',
  `phone` VARCHAR(20) DEFAULT NULL COMMENT '手机号',
  `email` VARCHAR(100) DEFAULT NULL COMMENT '邮箱',
  `avatar` VARCHAR(255) DEFAULT NULL COMMENT '头像URL',
  `student_id` VARCHAR(30) DEFAULT NULL COMMENT '学号',
  `real_name` VARCHAR(20) DEFAULT NULL COMMENT '真实姓名',
  `credit_score` INT DEFAULT 60 COMMENT '信用分(0-100)',
  `token_version` INT DEFAULT 0 COMMENT 'Token版本号(修改密码后+1,使旧token失效)',
  `role` VARCHAR(20) DEFAULT 'USER' COMMENT '角色: USER/ADMIN',
  `status` TINYINT DEFAULT 1 COMMENT '状态: 1正常 0禁用',
  `create_time` DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '注册时间',
  `update_time` DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `deleted` TINYINT DEFAULT 0 COMMENT '逻辑删除',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_username` (`username`),
  UNIQUE KEY `uk_phone` (`phone`),
  KEY `idx_email` (`email`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='用户表';

-- 书籍分类表
DROP TABLE IF EXISTS `book_category`;
CREATE TABLE `book_category` (
  `id` INT NOT NULL AUTO_INCREMENT COMMENT '分类ID',
  `name` VARCHAR(50) NOT NULL COMMENT '分类名称',
  `parent_id` INT DEFAULT 0 COMMENT '父分类ID，0为一级分类',
  `sort_order` INT DEFAULT 0 COMMENT '排序',
  `create_time` DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='书籍分类表';

-- 书籍表
DROP TABLE IF EXISTS `book`;
CREATE TABLE `book` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '书籍ID',
  `title` VARCHAR(200) NOT NULL COMMENT '书名',
  `author` VARCHAR(100) NOT NULL COMMENT '作者',
  `isbn` VARCHAR(20) DEFAULT NULL COMMENT 'ISBN号',
  `original_price` DECIMAL(10,2) DEFAULT NULL COMMENT '原价',
  `price` DECIMAL(10,2) NOT NULL COMMENT '售价',
  `condition_level` TINYINT NOT NULL COMMENT '成色: 1全新 2几乎全新 3良好 4一般 5较差',
  `category_id` INT NOT NULL COMMENT '分类ID',
  `description` TEXT COMMENT '描述',
  `cover_image` VARCHAR(255) DEFAULT NULL COMMENT '封面图URL',
  `status` VARCHAR(20) DEFAULT 'pending' COMMENT 'pending/approved/rejected/off_shelf/sold',
  `reject_reason` VARCHAR(500) DEFAULT NULL COMMENT '驳回原因',
  `user_id` BIGINT NOT NULL COMMENT '发布者ID',
  `view_count` INT DEFAULT 0 COMMENT '浏览量',
  `fav_count` INT DEFAULT 0 COMMENT '收藏量',
  `version` INT DEFAULT 0 COMMENT '乐观锁版本号',
  `create_time` DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '发布时间',
  `update_time` DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `deleted` TINYINT DEFAULT 0 COMMENT '逻辑删除',
  PRIMARY KEY (`id`),
  KEY `idx_user_id` (`user_id`),
  KEY `idx_category_id` (`category_id`),
  KEY `idx_status` (`status`),
  KEY `idx_title` (`title`),
  KEY `idx_price` (`price`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='书籍表';

-- 书籍图片表
DROP TABLE IF EXISTS `book_image`;
CREATE TABLE `book_image` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '图片ID',
  `book_id` BIGINT NOT NULL COMMENT '书籍ID',
  `image_url` VARCHAR(255) NOT NULL COMMENT '图片URL',
  `sort_order` INT DEFAULT 0 COMMENT '排序',
  `create_time` DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`id`),
  KEY `idx_book_id` (`book_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='书籍图片表';

-- 购物车表
DROP TABLE IF EXISTS `cart`;
CREATE TABLE `cart` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '购物车ID',
  `user_id` BIGINT NOT NULL COMMENT '用户ID',
  `book_id` BIGINT NOT NULL COMMENT '书籍ID',
  `create_time` DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '添加时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_user_book` (`user_id`, `book_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='购物车表';

-- 订单表
DROP TABLE IF EXISTS `order`;
CREATE TABLE `order` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '订单ID',
  `order_no` VARCHAR(32) NOT NULL COMMENT '订单号',
  `buyer_id` BIGINT NOT NULL COMMENT '买家ID',
  `seller_id` BIGINT NOT NULL COMMENT '卖家ID',
  `book_id` BIGINT NOT NULL COMMENT '书籍ID',
  `amount` DECIMAL(10,2) NOT NULL COMMENT '订单金额',
  `status` VARCHAR(20) DEFAULT 'pending' COMMENT '订单状态',
  `remark` VARCHAR(500) DEFAULT NULL COMMENT '买家备注',
  `pay_time` DATETIME DEFAULT NULL COMMENT '付款时间',
  `ship_time` DATETIME DEFAULT NULL COMMENT '发货时间',
  `receive_time` DATETIME DEFAULT NULL COMMENT '收货时间',
  `complete_time` DATETIME DEFAULT NULL COMMENT '完成时间',
  `cancel_time` DATETIME DEFAULT NULL COMMENT '取消时间',
  `address_id` BIGINT DEFAULT NULL COMMENT '收货地址ID',
  `create_time` DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `version` INT DEFAULT 0 COMMENT '乐观锁版本号',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_order_no` (`order_no`),
  KEY `idx_buyer_id` (`buyer_id`),
  KEY `idx_seller_id` (`seller_id`),
  KEY `idx_status` (`status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='订单表';

-- 评价表
DROP TABLE IF EXISTS `review`;
CREATE TABLE `review` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '评价ID',
  `order_id` BIGINT NOT NULL COMMENT '订单ID',
  `reviewer_id` BIGINT NOT NULL COMMENT '评价人ID',
  `target_user_id` BIGINT NOT NULL COMMENT '被评价人ID',
  `rating` TINYINT NOT NULL COMMENT '评分1-5',
  `content` VARCHAR(500) DEFAULT NULL COMMENT '评价内容',
  `create_time` DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '评价时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_order_reviewer` (`order_id`, `reviewer_id`),
  KEY `idx_target_user` (`target_user_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='评价表';

-- 收藏表
DROP TABLE IF EXISTS `favorite`;
CREATE TABLE `favorite` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '收藏ID',
  `user_id` BIGINT NOT NULL COMMENT '用户ID',
  `book_id` BIGINT NOT NULL COMMENT '书籍ID',
  `create_time` DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '收藏时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_user_book` (`user_id`, `book_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='收藏表';

-- 聊天消息表
DROP TABLE IF EXISTS `message`;
CREATE TABLE `message` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '消息ID',
  `from_id` BIGINT NOT NULL COMMENT '发送者ID',
  `to_id` BIGINT NOT NULL COMMENT '接收者ID',
  `content` TEXT NOT NULL COMMENT '消息内容',
  `msg_type` VARCHAR(20) DEFAULT 'text' COMMENT '消息类型: text/image',
  `is_read` TINYINT DEFAULT 0 COMMENT '是否已读',
  `create_time` DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '发送时间',
  PRIMARY KEY (`id`),
  KEY `idx_from_to` (`from_id`, `to_id`),
  KEY `idx_to_read` (`to_id`, `is_read`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='聊天消息表';

-- 公告表
DROP TABLE IF EXISTS `announcement`;
CREATE TABLE `announcement` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '公告ID',
  `title` VARCHAR(200) NOT NULL COMMENT '标题',
  `content` TEXT COMMENT '内容',
  `type` VARCHAR(20) DEFAULT 'text' COMMENT '类型: banner/轮播图, text/文字公告, popup/弹窗公告',
  `cover_image` VARCHAR(255) DEFAULT NULL COMMENT '封面图URL(轮播类型)',
  `link_url` VARCHAR(255) DEFAULT NULL COMMENT '点击跳转链接',
  `sort_order` INT DEFAULT 0 COMMENT '排序',
  `publisher_id` BIGINT DEFAULT NULL COMMENT '发布者ID',
  `status` TINYINT DEFAULT 1 COMMENT '状态: 1发布 0草稿',
  `create_time` DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '发布时间',
  `update_time` DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='公告表';

-- 反馈/举报表
DROP TABLE IF EXISTS `feedback`;
CREATE TABLE `feedback` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '反馈ID',
  `user_id` BIGINT NOT NULL COMMENT '反馈人ID',
  `type` VARCHAR(20) NOT NULL COMMENT '类型: bug/feature/report',
  `target_id` BIGINT DEFAULT NULL COMMENT '举报目标ID',
  `content` VARCHAR(500) NOT NULL COMMENT '反馈内容',
  `status` VARCHAR(20) DEFAULT 'pending' COMMENT '处理状态',
  `reply` VARCHAR(500) DEFAULT NULL COMMENT '管理员回复',
  `create_time` DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '提交时间',
  PRIMARY KEY (`id`),
  KEY `idx_user_id` (`user_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='反馈表';

-- 通知表
DROP TABLE IF EXISTS `notification`;
CREATE TABLE `notification` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '通知ID',
  `user_id` BIGINT NOT NULL COMMENT '接收用户ID',
  `type` VARCHAR(30) NOT NULL COMMENT '通知类型: order/message/system/review',
  `title` VARCHAR(200) NOT NULL COMMENT '通知标题',
  `content` VARCHAR(500) DEFAULT NULL COMMENT '通知内容',
  `related_id` BIGINT DEFAULT NULL COMMENT '关联业务ID',
  `is_read` TINYINT DEFAULT 0 COMMENT '是否已读',
  `create_time` DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '通知时间',
  PRIMARY KEY (`id`),
  KEY `idx_user_read` (`user_id`, `is_read`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='通知表';

-- 操作日志表
DROP TABLE IF EXISTS `audit_log`;
CREATE TABLE `audit_log` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '日志ID',
  `operator_id` BIGINT NOT NULL COMMENT '操作人ID',
  `action` VARCHAR(50) NOT NULL COMMENT '操作类型',
  `target_type` VARCHAR(30) NOT NULL COMMENT '操作对象类型',
  `target_id` BIGINT DEFAULT NULL COMMENT '操作对象ID',
  `detail` TEXT COMMENT '操作详情',
  `ip` VARCHAR(50) DEFAULT NULL COMMENT '操作IP',
  `create_time` DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '操作时间',
  PRIMARY KEY (`id`),
  KEY `idx_operator` (`operator_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='操作日志表';

-- 用户设备表
DROP TABLE IF EXISTS `user_device`;
CREATE TABLE `user_device` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '记录ID',
  `user_id` BIGINT NOT NULL COMMENT '用户ID',
  `device_fingerprint` VARCHAR(64) NOT NULL COMMENT '设备指纹哈希',
  `ip_address` VARCHAR(50) DEFAULT NULL COMMENT '最近登录IP',
  `last_login_time` DATETIME DEFAULT NULL COMMENT '最近登录时间',
  `create_time` DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '首次关联时间',
  PRIMARY KEY (`id`),
  KEY `idx_user_id` (`user_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='用户设备表';

-- 收货地址表
DROP TABLE IF EXISTS `address`;
CREATE TABLE `address` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '地址ID',
  `user_id` BIGINT NOT NULL COMMENT '用户ID',
  `receiver_name` VARCHAR(30) NOT NULL COMMENT '收货人姓名',
  `phone` VARCHAR(20) NOT NULL COMMENT '收货人手机号',
  `province` VARCHAR(20) DEFAULT NULL COMMENT '省份',
  `city` VARCHAR(20) DEFAULT NULL COMMENT '城市',
  `district` VARCHAR(20) DEFAULT NULL COMMENT '区/县',
  `detail` VARCHAR(200) NOT NULL COMMENT '详细地址',
  `is_default` TINYINT DEFAULT 0 COMMENT '是否默认地址',
  `create_time` DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  KEY `idx_user_id` (`user_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='收货地址表';

-- 纠纷表
DROP TABLE IF EXISTS `dispute`;
CREATE TABLE `dispute` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '纠纷ID',
  `order_id` BIGINT NOT NULL COMMENT '关联订单ID',
  `initiator_id` BIGINT NOT NULL COMMENT '发起人ID',
  `type` VARCHAR(30) NOT NULL COMMENT '纠纷类型',
  `reason` VARCHAR(500) NOT NULL COMMENT '纠纷原因',
  `evidence` TEXT COMMENT '证据(JSON)',
  `status` VARCHAR(20) DEFAULT 'pending' COMMENT '处理状态',
  `result` VARCHAR(20) DEFAULT NULL COMMENT '仲裁结果',
  `handler_id` BIGINT DEFAULT NULL COMMENT '处理人ID',
  `handle_note` VARCHAR(500) DEFAULT NULL COMMENT '处理备注',
  `create_time` DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `resolve_time` DATETIME DEFAULT NULL COMMENT '解决时间',
  PRIMARY KEY (`id`),
  KEY `idx_order_id` (`order_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='纠纷表';

-- 插入默认分类数据
INSERT INTO `book_category` (`name`, `parent_id`, `sort_order`) VALUES
('计算机科学', 0, 1),
('数学', 0, 2),
('外语', 0, 3),
('文学', 0, 4),
('经济管理', 0, 5),
('理工科', 0, 6),
('法学', 0, 7),
('艺术', 0, 8),
('考研考公', 0, 9),
('其他', 0, 10),
('编程语言', 1, 1),
('数据结构与算法', 1, 2),
('操作系统', 1, 3),
('计算机网络', 1, 4),
('数据库', 1, 5),
('高等数学', 2, 1),
('线性代数', 2, 2),
('概率统计', 2, 3),
('大学英语', 3, 1),
('英语四六级', 3, 2),
('雅思托福', 3, 3),
('中国文学', 4, 1),
('外国文学', 4, 2),
('微观经济学', 5, 1),
('宏观经济学', 5, 2),
('管理学', 5, 3);

-- 插入管理员账号 (密码: admin123)
INSERT INTO `user` (`username`, `password`, `nickname`, `role`, `credit_score`, `token_version`, `status`) VALUES
('admin', '$2b$12$frTMMMOh46ndYzq.Lgd3COGvjzjkV4iu2AWYmohVjt8s2Vlz7kqmG', '系统管理员', 'ADMIN', 100, 0, 1);

-- 如果数据库已存在,执行以下语句兼容旧版本
-- ALTER TABLE `user` ADD COLUMN `token_version` INT DEFAULT 0 COMMENT 'Token版本号' AFTER `credit_score`;
