-- V8/V9 升级前 preflight（Flyway beforeMigrate 回调，只做 DML）。
-- 作用：在创建唯一索引前清理历史重复数据；表不存在（全新库）时自动跳过。
-- 仍有重复时由 V8 唯一索引直接报错，避免带病上线。
-- 排查用只读脚本：scripts/preflight_v8_v9.sql。

-- 1. 手机号：空串置 NULL，重复值保留最早一条。
SET @pf_has_user = (SELECT COUNT(*) FROM information_schema.tables
                    WHERE table_schema = DATABASE() AND table_name = 'user');
SET @pf_has_uk_phone = (SELECT COUNT(*) FROM information_schema.statistics
                        WHERE table_schema = DATABASE() AND table_name = 'user' AND index_name = 'uk_phone');
SET @pf_sql = IF(@pf_has_user > 0 AND @pf_has_uk_phone = 0,
  'UPDATE `user` SET `phone` = NULL WHERE `phone` IS NOT NULL AND CHAR_LENGTH(TRIM(`phone`)) = 0',
  'DO 0');
PREPARE pf_stmt FROM @pf_sql;
EXECUTE pf_stmt;
DEALLOCATE PREPARE pf_stmt;

SET @pf_sql = IF(@pf_has_user > 0 AND @pf_has_uk_phone = 0,
  'UPDATE `user` u JOIN (SELECT `phone`, MIN(`id`) AS keep_id FROM `user` WHERE `phone` IS NOT NULL GROUP BY `phone` HAVING COUNT(*) > 1) d ON u.`phone` = d.`phone` AND u.`id` <> d.`keep_id` SET u.`phone` = NULL',
  'DO 0');
PREPARE pf_stmt FROM @pf_sql;
EXECUTE pf_stmt;
DEALLOCATE PREPARE pf_stmt;

-- 2. 渠道交易号：重复值置 NULL（保留最早一条）。
SET @pf_has_payment = (SELECT COUNT(*) FROM information_schema.tables
                       WHERE table_schema = DATABASE() AND table_name = 'payment_order');
SET @pf_has_trade_index = (SELECT COUNT(*) FROM information_schema.statistics
                           WHERE table_schema = DATABASE() AND table_name = 'payment_order'
                             AND index_name = 'uk_provider_trade_no');
SET @pf_sql = IF(@pf_has_payment > 0 AND @pf_has_trade_index = 0,
  'UPDATE `payment_order` p JOIN (SELECT `provider_trade_no`, MIN(`id`) AS keep_id FROM `payment_order` WHERE `provider_trade_no` IS NOT NULL GROUP BY `provider_trade_no` HAVING COUNT(*) > 1) d ON p.`provider_trade_no` = d.`provider_trade_no` AND p.`id` <> d.`keep_id` SET p.`provider_trade_no` = NULL',
  'DO 0');
PREPARE pf_stmt FROM @pf_sql;
EXECUTE pf_stmt;
DEALLOCATE PREPARE pf_stmt;

-- 3. 退款单：同一 payment_id + after_sale_id 只保留最早一条。
SET @pf_has_refund = (SELECT COUNT(*) FROM information_schema.tables
                      WHERE table_schema = DATABASE() AND table_name = 'refund_order');
SET @pf_has_refund_index = (SELECT COUNT(*) FROM information_schema.statistics
                            WHERE table_schema = DATABASE() AND table_name = 'refund_order'
                              AND index_name = 'uk_payment_after_sale');
SET @pf_sql = IF(@pf_has_refund > 0 AND @pf_has_refund_index = 0,
  'DELETE r FROM `refund_order` r JOIN (SELECT `payment_id`, `after_sale_id`, MIN(`id`) AS keep_id FROM `refund_order` WHERE `after_sale_id` IS NOT NULL GROUP BY `payment_id`, `after_sale_id` HAVING COUNT(*) > 1) d ON r.`payment_id` = d.`payment_id` AND r.`after_sale_id` = d.`after_sale_id` AND r.`id` <> d.`keep_id`',
  'DO 0');
PREPARE pf_stmt FROM @pf_sql;
EXECUTE pf_stmt;
DEALLOCATE PREPARE pf_stmt;

-- 4. 同一订单多条 success：保留最早（id 最小）一条，其余标记待对账。
--    必须在 V10 创建 uk_active_order 之前执行，否则唯一键无法建立；
--    与 V13 逻辑一致，V13 用于已迁移库的幂等兜底。
SET @pf_has_payment_success = (SELECT COUNT(*) FROM information_schema.tables
                               WHERE table_schema = DATABASE() AND table_name = 'payment_order');
SET @pf_sql = IF(@pf_has_payment_success > 0,
  "UPDATE `payment_order` p JOIN (SELECT `order_id`, MIN(`id`) AS keep_id FROM `payment_order` WHERE `status` = 'success' GROUP BY `order_id` HAVING COUNT(*) > 1) d ON p.`order_id` = d.`order_id` SET p.`status` = 'needs_reconcile', p.`fail_reason` = 'duplicate_success_needs_reconcile', p.`version` = p.`version` + 1, p.`updated_at` = NOW() WHERE p.`status` = 'success' AND p.`id` <> d.`keep_id`",
  'DO 0');
PREPARE pf_stmt FROM @pf_sql;
EXECUTE pf_stmt;
DEALLOCATE PREPARE pf_stmt;

