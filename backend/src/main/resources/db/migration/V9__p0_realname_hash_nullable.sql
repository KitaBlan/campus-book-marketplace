-- 身份证号改用 HMAC 后，历史无盐 SHA-256 列允许为空（保留旧数据，不再写入）。
ALTER TABLE `real_name_verification`
  MODIFY COLUMN `id_no_hash` CHAR(64) DEFAULT NULL COMMENT '历史 SHA-256（已弃用）';
