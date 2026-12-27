#!/usr/bin/env bash
# 启动前端开发服务器（5173）
set -e
cd "$(dirname "$0")/../frontend"

if [ ! -d node_modules ]; then
  echo "==> 安装前端依赖"
  npm install
fi

exec npm run dev
