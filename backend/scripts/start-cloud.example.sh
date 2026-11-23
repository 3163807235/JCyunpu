#!/usr/bin/env bash
# 家传云谱后端 · 云服务器试跑示例（复制为 start-cloud.sh 后改密码再执行）
# 重要：Spring Boot 不会自动读取同目录 .env，必须 export 或写进 systemd Environment=
set -euo pipefail

DIR="$(cd "$(dirname "$0")/.." && pwd)"
JAR="${JAR:-$DIR/target/jcyunpu-server-0.1.0-SNAPSHOT.jar}"

if [[ ! -f "$JAR" ]]; then
  echo "找不到 jar：$JAR"
  echo "请先在本地 mvn -DskipTests package，再上传 target/*.jar"
  exit 1
fi

# —— 必改：与云上真实 MySQL / Redis 一致 ——
export SERVER_PORT="${SERVER_PORT:-8080}"
export SPRING_PROFILES_ACTIVE="${SPRING_PROFILES_ACTIVE:-local}"

export MYSQL_HOST="${MYSQL_HOST:-127.0.0.1}"
export MYSQL_PORT="${MYSQL_PORT:-3306}"
export MYSQL_DB="${MYSQL_DB:-jcyunpu}"
export MYSQL_USER="${MYSQL_USER:-jcyunpu}"
export MYSQL_PASSWORD="${MYSQL_PASSWORD:-change_me}"

export REDIS_HOST="${REDIS_HOST:-127.0.0.1}"
export REDIS_PORT="${REDIS_PORT:-6379}"
export REDIS_PASSWORD="${REDIS_PASSWORD:-}"

# 试跑：本地落盘，避免未装 MinIO 时 @PostConstruct 直接挂掉
export STORAGE_TYPE="${STORAGE_TYPE:-local}"
export STORAGE_LOCAL_ROOT="${STORAGE_LOCAL_ROOT:-$DIR/data/objects}"

# JWT 生产务必改掉
export JWT_ACCESS_SECRET="${JWT_ACCESS_SECRET:-change_me_access_cloud}"
export JWT_REFRESH_SECRET="${JWT_REFRESH_SECRET:-change_me_refresh_cloud}"

# 短信/支付继续 Mock（真短信再关）
export SMS_MOCK_ENABLED="${SMS_MOCK_ENABLED:-true}"
export SMS_MOCK_CODE="${SMS_MOCK_CODE:-123456}"
export PAYMENT_MOCK_ENABLED="${PAYMENT_MOCK_ENABLED:-true}"

# profile=local 时已排除 RabbitAutoConfiguration，可不启 RabbitMQ
# 若改成 prod/无 profile，必须再装 RabbitMQ 并配置 RABBITMQ_*

echo "==> java -jar $JAR  (profile=$SPRING_PROFILES_ACTIVE storage=$STORAGE_TYPE)"
exec java -jar "$JAR"
