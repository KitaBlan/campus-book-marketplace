-- P0 第三阶段：清理历史无盐 SHA-256 身份证哈希。
-- 不修改 V1-V11 历史迁移，只追加增量变更。
-- 注：退款重试所需的 (status, next_retry_at) 组合索引建在 V8（idx_status_retry），此处不重复创建。

UPDATE `real_name_verification`
SET `id_no_hash` = NULL
WHERE `id_no_hash` IS NOT NULL;
