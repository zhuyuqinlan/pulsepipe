# 配置参考

所有配置集中在 `pulsepipe-api/src/main/resources/application.yml`，全部支持环境变量覆盖（`${VAR:default}`）。部署凭据见 `.env.example`。

## 基础设施端口

| 服务 | 宿主机端口 | 说明 |
|------|-----------|------|
| pulsepipe-api (HTTP) | 9134 | `/api/health`、`/api/events`、knife4j UI `/doc.html` |
| EMQX (MQTT) | 1883 | 设备接入；Dashboard 18083 |
| Kafka EXTERNAL | 29092 | 宿主机/Java 客户端用；9092 仅容器内网络 |
| TimescaleDB | 5432 | Postgres 协议 |
| RustFS (S3) | 9000 | Console 9001 |

## 应用配置（`pulsepipe.*`）

### MQTT 接入（`pulsepipe.mqtt.*`）

| 配置 | 环境变量 | 默认 | 说明 |
|------|---------|------|------|
| `enabled` | `MQTT_INGEST_ENABLED` | `true` | 关闭后仅运行 API（测试/纯查询场景） |
| `broker` | `MQTT_HOST` / `MQTT_PORT` | `tcp://localhost:1883` | EMQX 地址 |
| `client-id` | — | `pulsepipe-ingest-1` | 固定 clientId + `cleanSession=false`，断线消息不丢 |
| `username` / `password` | `MQTT_USERNAME` / `MQTT_PASSWORD` | `pulsepipe` | EMQX 内置数据库认证，由 `emqx-auth-init` 注册 |
| `topic-filter` | — | `device/+/telemetry` | 订阅的 topic 过滤器 |
| `qos` | — | `1` | 订阅 QoS |
| `clean-session` | — | `false` | 持久会话 |
| `queue-capacity` | — | `10000` | 回调线程→分发线程的有界队列；满了事件被丢弃并计数（`queueDropped`），背压可见 |
| `dispatcher-threads` | — | `4` | 队列→Kafka producer 的分发线程数 |

### Kafka（`pulsepipe.kafka.*`）

| 配置 | 环境变量 | 默认 | 说明 |
|------|---------|------|------|
| `bootstrap-servers` | `KAFKA_BOOTSTRAP` | `localhost:29092` | 注意是 29092 不是 9092 |
| `topic` | — | `pulsepipe.events` | 启动时由 KafkaAdmin 幂等创建 |
| `topic-partitions` / `topic-replication-factor` | — | 3 / 1 | 仅首次建 topic 生效 |
| `producer.batch-size` / `linger-ms` / `buffer-memory` | — | 64KB / 10ms / 32MB | producer 微批参数；acks=all + 幂等 + lz4 固定写在代码里 |
| `consumer.group-id` | — | `pulsepipe-consumer` | 消费组，可水平扩展 |
| `consumer.concurrency` | — | 3 | 容器并发（= 线程池大小） |
| `consumer.max-poll-records` | — | `1000` | 单次拉取上限 |
| `consumer.handler-max-retries` | — | 3 | 单批写库最大尝试次数（含首次），耗尽后整批丢弃（毒丸保护，ERROR 日志 + 计数） |
| `consumer.handler-retry-backoff-ms` | — | 1000 | 重试退避；注意 3 次 × 退避 + 写库耗时会占用 `max.poll.interval.ms`（300s）配额 |

### TimescaleDB / 数据源

| 配置 | 环境变量 | 默认 |
|------|---------|------|
| 数据源 URL | `DB_HOST` / `DB_PORT` / `DB_NAME`（或 `POSTGRES_DB`） | `localhost:5432/pulsepipe` |
| 用户名 / 密码 | `POSTGRES_USER` / `POSTGRES_PASSWORD` | `pulsepipe` |
| Hikari 连接池 | — | max 10, idle 2, lifetime 30min |

### RustFS（`pulsepipe.rustfs.*`）

| 配置 | 环境变量 | 默认 | 说明 |
|------|---------|------|------|
| `endpoint` | `RUSTFS_HOST` / `RUSTFS_S3_PORT` | `http://localhost:9000` | S3 API 地址 |
| `access-key` / `secret-key` | `RUSTFS_ACCESS_KEY` / `RUSTFS_SECRET_KEY` | `pulsepipe` / `change-me` | 凭据缺失时应用仍可启动，访问时才报错 |
| `bucket` | `STORAGE_BUCKET` | `pulsepipe` | 桶由 `rustfs-bucket-init` 容器幂等创建，后端不自动建桶 |
| `verify-on-startup` | — | `false` | **当前未接入任何启动逻辑（预留配置）** |

> RustFS 归档链路目前未接入事件管道，仅健康检查（`/api/health` 中 rustfs 状态）与集成测试在用。

### CORS 跨域（`pulsepipe.cors.*`）

| 配置 | 环境变量 | 默认 | 说明 |
|------|---------|------|------|
| `allowed-origins` | `CORS_ALLOWED_ORIGINS` | `*` | `/api/**` 允许的跨域来源（多个用英文逗号分隔），供独立前端数据大屏开发调试使用 |

## 运行

```bash
make infra          # 启动基础设施（首次自动生成 .env）
set -a; source .env; set +a
java -jar pulsepipe-api/target/pulsepipe-api-0.1.0-SNAPSHOT.jar
make simulate N=100 D=10 I=30   # 设备模拟器
```
