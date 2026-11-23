#!/usr/bin/env bash
# 启动前自检：MySQL / Redis 端口是否通（不保证账号密码正确）
set -euo pipefail

MYSQL_HOST="${MYSQL_HOST:-127.0.0.1}"
MYSQL_PORT="${MYSQL_PORT:-3306}"
REDIS_HOST="${REDIS_HOST:-127.0.0.1}"
REDIS_PORT="${REDIS_PORT:-6379}"

check() {
  local host=$1 port=$2 name=$3
  if command -v nc >/dev/null 2>&1; then
    if nc -z -w 3 "$host" "$port"; then
      echo "[ok] $name $host:$port"
    else
      echo "[fail] $name 连不上 $host:$port —— 这是启动失败最常见原因"
      return 1
    fi
  else
    (echo >/dev/tcp/"$host"/"$port") >/dev/null 2>&1 \
      && echo "[ok] $name $host:$port" \
      || { echo "[fail] $name 连不上 $host:$port"; return 1; }
  fi
}

echo "JAVA: $(java -version 2>&1 | head -n1 || echo '未安装 Java')"
check "$MYSQL_HOST" "$MYSQL_PORT" "MySQL" || true
check "$REDIS_HOST" "$REDIS_PORT" "Redis" || true
echo "提示：库名需已创建（CREATE DATABASE jcyunpu ...）；账号密码用环境变量注入，.env 文件不会自动生效。"
