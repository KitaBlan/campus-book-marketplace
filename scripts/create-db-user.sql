-- =====================================================================
-- 最小权限数据库账号模板（MySQL 8）
-- 用法：把 change-me-* 替换为强密码后执行，或直接使用 scripts/create-db-user.sh
--   mysql -uroot -p < scripts/create-db-user.sql
-- =====================================================================

-- 运行账号：只允许业务表的增删改查，不能改结构、不能 DROP
CREATE USER IF NOT EXISTS 'bookmarket_app'@'%' IDENTIFIED BY 'change-me-app';
GRANT SELECT, INSERT, UPDATE, DELETE ON `bookmarket`.* TO 'bookmarket_app'@'%';

-- 迁移账号：仅供 Flyway 使用，具备 DDL 权限但不含 GRANT / FILE / SUPER
CREATE USER IF NOT EXISTS 'bookmarket_migrator'@'%' IDENTIFIED BY 'change-me-migrator';
GRANT SELECT, INSERT, UPDATE, DELETE, CREATE, ALTER, INDEX, DROP, REFERENCES
  ON `bookmarket`.* TO 'bookmarket_migrator'@'%';

FLUSH PRIVILEGES;

-- 检查：
-- SHOW GRANTS FOR 'bookmarket_app'@'%';
-- SHOW GRANTS FOR 'bookmarket_migrator'@'%';
