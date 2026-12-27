#!/usr/bin/env bash
# 启动后端：自动加载 .env，打包（如缺 jar），并把 Flyway 迁移与演示数据交给应用执行。
set -euo pipefail
cd "$(dirname "$0")/../backend"

if [ -f ../.env ]; then
  set -a
  # shellcheck disable=SC1091
  . ../.env
  set +a
fi

if [ ! -f target/bookmarket.jar ]; then
  echo "==> 未找到 target/bookmarket.jar，开始打包"
  mvn -B -q -DskipTests package
fi

export LOG_DIR="${LOG_DIR:-../logs}"
mkdir -p "$LOG_DIR"
# 数据库口令统一由 APP_DB_PASSWORD / MIGRATOR_DB_PASSWORD 注入（见 .env.example）
if [ -z "${APP_DB_PASSWORD:-}" ] && [ "${SPRING_PROFILES_ACTIVE:-}" != "demo" ]; then
  echo "==> 提示：APP_DB_PASSWORD 未设置，非 demo 启动会被启动校验拒绝" >&2
fi
echo "==> 启动后端端口 ${SERVER_PORT:-8080}，日志目录 ${LOG_DIR}"
exec java ${JAVA_OPTS:-} -jar target/bookmarket.jar
