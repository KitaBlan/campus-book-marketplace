#!/usr/bin/env bash
# 初始化开发/演示数据库：建库 + 最小权限账号，表结构与演示数据由 Flyway 在应用启动时执行。
# 用法：
#   APP_DB_PASSWORD=xxx MIGRATOR_DB_PASSWORD=yyy bash scripts/create-db-user.sh   # 先建账号
#   MYSQL_ARGS="-uroot -p" bash scripts/init-db.sh --reset               # 可选：重建库
set -euo pipefail
cd "$(dirname "$0")/.."

DB_NAME="${DB_NAME:-bookmarket}"
DB_USER="${DB_USER:-bookmarket_app}"
FLYWAY_USER="${FLYWAY_USER:-bookmarket_migrator}"
MYSQL_BIN="${MYSQL_BIN:-mysql}"
MYSQL_ARGS="${MYSQL_ARGS:--uroot -p}"

if [ "${1:-}" = "--reset" ]; then
  echo "==> 删除并重建数据库 ${DB_NAME}（仅开发/演示环境！）"
  $MYSQL_BIN $MYSQL_ARGS -e "DROP DATABASE IF EXISTS \`${DB_NAME}\`;"
fi

bash "$(dirname "$0")/create-db-user.sh"

cat <<EOF
==> 完成。接下来：
    1. cp .env.example .env 并填写 DB_USER=${DB_USER} / APP_DB_PASSWORD / FLYWAY_USER=${FLYWAY_USER} / MIGRATOR_DB_PASSWORD
    2. bash scripts/start-backend.sh   # 首次启动会自动执行 Flyway 迁移
    3. 演示数据：SPRING_PROFILES_ACTIVE=demo（默认）
EOF
