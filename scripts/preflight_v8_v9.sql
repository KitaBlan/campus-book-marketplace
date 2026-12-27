-- V8/V9 升级前排查脚本（只读，不修改数据）。
-- 用途：在已有业务数据的库从 V7 升级前，先确认以下查询均返回 0；
--       若有结果，请先人工清理或备份后由 DBA 处理。
-- 应用启动时 Flyway 回调 db/migration/beforeMigrate.sql 会自动清理手机号/渠道交易号/退款重复，
-- 仍有重复时由 V8 唯一索引报错，迁移失败、启动随之中止。

-- 1. 重复手机号（V8 会建 uk_phone）
SELECT `phone`, COUNT(*) AS cnt, GROUP_CONCAT(`id`) AS ids
FROM `user`
WHERE `phone` IS NOT NULL AND `phone` <> ''
GROUP BY `phone`
HAVING COUNT(*) > 1;

-- 2. 空字符串手机号（V8 会置为 NULL）
SELECT COUNT(*) AS empty_phone_rows FROM `user` WHERE `phone` = '';

-- 3. 重复渠道交易号（V8 会建 uk_provider_trade_no）
SELECT `provider_trade_no`, COUNT(*) AS cnt, GROUP_CONCAT(`id`) AS ids
FROM `payment_order`
WHERE `provider_trade_no` IS NOT NULL
GROUP BY `provider_trade_no`
HAVING COUNT(*) > 1;

-- 4. 同一支付单 + 售后单的重复退款单（V8 会建 uk_payment_after_sale）
SELECT `payment_id`, `after_sale_id`, COUNT(*) AS cnt, GROUP_CONCAT(`id`) AS ids
FROM `refund_order`
WHERE `after_sale_id` IS NOT NULL
GROUP BY `payment_id`, `after_sale_id`
HAVING COUNT(*) > 1;

-- 5. 历史实名缺少 HMAC（V11 会强制用户重新认证）
SELECT COUNT(*) AS legacy_realname_rows
FROM `real_name_verification`
WHERE `status` = 'verified' AND (`id_no_hmac` IS NULL OR `id_no_hmac` = '');

-- 6. 重复实名 HMAC（V11 会保留最早一条并重置其余记录）
SELECT `id_no_hmac`, COUNT(*) AS cnt, GROUP_CONCAT(`id`) AS ids
FROM `real_name_verification`
WHERE `id_no_hmac` IS NOT NULL
GROUP BY `id_no_hmac`
HAVING COUNT(*) > 1;
