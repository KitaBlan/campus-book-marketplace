#!/usr/bin/env bash
# MySQL 逻辑备份：单事务一致性快照 + gzip 压缩 + 本地保留 N 天。
# 用法：APP_DB_PASSWORD=xxx bash scripts/backup.sh [备份目录]
# 建议由 cron 每日执行，并把备份目录同步到对象存储/异地。
set -euo pipefail
cd "$(dirname "$0")/.."

if [ -f .env ]; then
  set -a
  # shellcheck disable=SC1091
  . ./.env
  set +a
fi

BACKUP_DIR="${1:-${BACKUP_DIR:-./backups}}"
RETENTION_DAYS="${BACKUP_RETENTION_DAYS:-14}"
DB_HOST="${DB_HOST:-127.0.0.1}"
DB_PORT="${DB_PORT:-3306}"
DB_NAME="${DB_NAME:-bookmarket}"
# 备份需要读取全部数据，使用迁移账号或专用备份账号，不要复用只读运行账号
BACKUP_USER="${BACKUP_USER:-${FLYWAY_USER:-bookmarket_migrator}}"
BACKUP_PASSWORD="${BACKUP_PASSWORD:-${MIGRATOR_DB_PASSWORD:?please export MIGRATOR_DB_PASSWORD or BACKUP_PASSWORD}}"
MYSQLDUMP_BIN="${MYSQLDUMP_BIN:-mysqldump}"

if ! command -v "$MYSQLDUMP_BIN" >/dev/null 2>&1; then
  echo "!! 未找到 $MYSQLDUMP_BIN，请安装 mysql-client 或设置 MYSQLDUMP_BIN" >&2
  exit 1
fi

mkdir -p "$BACKUP_DIR"
STAMP="$(date +%Y%m%d-%H%M%S)"
FILE="${BACKUP_DIR}/${DB_NAME}-${STAMP}.sql.gz"

echo "==> 备份 ${DB_NAME}@${DB_HOST}:${DB_PORT} -> ${FILE}"
MYSQL_PWD="$BACKUP_PASSWORD" "$MYSQLDUMP_BIN" \
  -h "$DB_HOST" -P "$DB_PORT" -u "$BACKUP_USER" \
  --single-transaction --quick --no-tablespaces --triggers \
  --set-gtid-purged=OFF --default-character-set=utf8mb4 \
  "$DB_NAME" | gzip -9 > "$FILE"

SIZE="$(du -h "$FILE" | cut -f1)"
echo "==> 完成，大小 ${SIZE}"

# 完整性校验：gzip 可解压且包含建表语句
if [ ! -s "$FILE" ]; then
  echo "!! 备份文件为空：${FILE}" >&2
  exit 1
fi
if ! gzip -t "$FILE"; then
  echo "!! 备份 gzip 校验失败：${FILE}" >&2
  exit 1
fi
if ! gzip -dc "$FILE" | grep -q 'CREATE TABLE'; then
  echo "!! 备份内容缺少建表语句：${FILE}" >&2
  exit 1
fi
echo "==> 校验通过（gzip -t + CREATE TABLE）"

echo "==> 清理 ${RETENTION_DAYS} 天前的本地备份"
find "$BACKUP_DIR" -name "${DB_NAME}-*.sql.gz" -type f -mtime "+${RETENTION_DAYS}" -print -delete || true

echo "==> 恢复示例：gunzip -c ${FILE} | mysql -h HOST -u USER -p ${DB_NAME}"
