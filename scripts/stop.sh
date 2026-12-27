#!/usr/bin/env bash
# 停止由本仓库启动的后端/前端进程
pkill -f "bookmarket-1.0.0.jar" 2>/dev/null && echo "backend stopped" || echo "backend not running"
pkill -f "vite --host 0.0.0.0" 2>/dev/null && echo "frontend stopped" || echo "frontend not running"
