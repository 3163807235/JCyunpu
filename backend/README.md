# jcyunpu-server（家传云谱后端）

文档驱动开仓骨架。**权威约定**见仓库根目录：

- [`docs/backend/README.md`](../docs/backend/README.md)
- [技术选型与架构](../docs/backend/家传云谱·后端技术选型与架构_v0.1.md)（Java17 / Boot3 / MyBatis-Plus / MySQL / Redis / RabbitMQ / Maven）
- [OpenAPI P0 目录](../docs/backend/家传云谱·OpenAPI接口目录草案_v0.1.md)
- [数据库大纲](../docs/backend/家传云谱·数据库设计大纲_v0.1.md)
- [开仓约定与沙箱](../docs/backend/家传云谱·开仓约定与沙箱策略_v0.1.md)

统一响应 `{ code, msg, data }` · 分页 `current/size/records/total` · 见根目录《必读文档》。

## 当前进度

| 项 | 状态 |
|----|------|
| Maven 骨架 / Compose / `.env.example` | ✅ |
| Flyway `V1__init_schema.sql`（MVP 表，不含 renewal_item） | ✅ |
| common（ApiResponse / 异常 / UserContext） | ✅ |
| `GET /api/meta/ping` | ✅ |
| JWT + P0 `auth`（短信 Mock / 注册登录刷新登出重置 / user/info） | ✅ |
| P0 `genealogy` + `member` | ⏳ 下一迭代 |

### Auth 冒烟（依赖 MySQL + Redis）

```bash
# 发码（Mock 固定 123456，见日志）
curl -X POST http://localhost:8080/api/auth/sms/send -H "Content-Type: application/json" -d "{\"phone\":\"13800138000\",\"scene\":\"register\"}"

# 注册
curl -X POST http://localhost:8080/api/auth/register -H "Content-Type: application/json" -d "{\"phone\":\"13800138000\",\"smsCode\":\"123456\",\"password\":\"pass1234\"}"

# 登录
curl -X POST http://localhost:8080/api/auth/login -H "Content-Type: application/json" -d "{\"phone\":\"13800138000\",\"password\":\"pass1234\",\"loginType\":\"password\"}"
```

## 本地启动

```bash
# 1. 依赖（本机已有 MySQL80 时不要起 mysql，避免 3306 冲突）
cd backend
docker compose up -d redis rabbitmq
# 可选：docker compose up -d minio
# 全容器 MySQL：先停本机 MySQL，再 docker compose --profile full up -d

# 2. 环境
cp .env.example .env   # 已有 .env 可跳过；指向本机库 jcyunpu

# 3. 运行（JDK 17+ / Maven；需把 .env 导出到环境变量或 IDE 注入）
mvn spring-boot:run
```

- 探活：`GET http://localhost:8080/api/meta/ping`
- Actuator：`GET http://localhost:8080/actuator/health`
- Swagger：`http://localhost:8080/swagger-ui.html`
- RabbitMQ 管理台：`http://localhost:15672`（guest/guest）
- MinIO 控制台：`http://localhost:9001`（minioadmin/minioadmin）

Flyway 在应用启动时自动执行 `src/main/resources/db/migration`。

## 云服务器试跑（只上传 jar）

> 改完功能后如何快速上云（半自动 / CI）见方案稿（**暂不执行**）：[`docs/家传云谱·云服务器快速发布方案_v0.1.md`](../docs/家传云谱·云服务器快速发布方案_v0.1.md)。

**Spring Boot 不会自动读 jar 旁的 `.env`。** 本地 IDE / `source .env` 能跑，不等于 `java -jar` 能跑。

### 启动前检查清单

| 项 | 要求 |
|----|------|
| JDK | **17+**（推荐 17/21） |
| MySQL | 已建库 `jcyunpu`，账号密码与环境变量一致；8080 进程会连库并跑 Flyway |
| Redis | **必须可连**（短信码 / JWT 黑名单 / 编辑锁都用 Redis） |
| RabbitMQ | `SPRING_PROFILES_ACTIVE=local` 时已排除，可暂不装 |
| 对象存储 | 试跑请用 `STORAGE_TYPE=local`；若照抄 `.env.example` 的 `minio` 且未起 MinIO，**启动即挂** |

### 推荐命令

```bash
# 上传 jar 后
chmod +x scripts/check-deps.sh scripts/start-cloud.example.sh
# 先改 start-cloud.example.sh 里的 MYSQL_* / REDIS_*，再：
export MYSQL_HOST=127.0.0.1 MYSQL_USER=... MYSQL_PASSWORD=... MYSQL_DB=jcyunpu
export REDIS_HOST=127.0.0.1
export SPRING_PROFILES_ACTIVE=local STORAGE_TYPE=local
bash scripts/check-deps.sh
java -jar jcyunpu-server-0.1.0-SNAPSHOT.jar
# 或：bash scripts/start-cloud.example.sh
```

### 日志里常见报错对照

| 日志关键词 | 原因 |
|------------|------|
| `Communications link failure` / `Access denied` | MySQL 地址/库名/账号密码不对，或未建库 |
| `Unable to connect to Redis` / `Connection refused :6379` | Redis 未启动或主机填错 |
| `MinIO 不可用` | `STORAGE_TYPE=minio` 但 MinIO 未就绪 → 改 `local` |
| `RabbitMQ` / `Connection refused :5672` | 没用 `local` profile，却没装 RabbitMQ |
| `UnsupportedClassVersionError` | Java 版本过低 |

探活成功标志：`curl http://127.0.0.1:8080/api/meta/ping`

## 实现顺序（文档 §4）

1. ~~骨架~~  
2. ~~JWT 鉴权 + `auth`~~  
3. `genealogy` + `member`  
4. `person` / `relationship`  
5. `subscription`（支付 Mock）  
6. 前端联调关 Mock  

## 分支建议

`main` 可发布；特性用 `feature/*`。
