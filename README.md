# PulsePipe

面向工业设备、IoT 和机器人的**实时事件采集与处理平台** MVP。

设备通过 MQTT 上报遥测事件，经过 EMQX、Kafka，最终批量幂等地写入 TimescaleDB；
RustFS（S3 兼容对象存储）用于后续历史事件归档。

## 架构

```text
MQTT 设备 (pulsepipe-simulator / 真实设备)
    │  MQTT QoS 1, topic: device/{deviceId}/telemetry
    ▼
EMQX ──► Java MQTT Client (pulsepipe-api, 自动重连 + 有界队列)
    │        回调线程只解析入队, 不做 DB 操作
    ▼
Kafka (KRaft, topic: pulsepipe.events, key = eventId)
    │        异步生产者 acks=all; 批量消费
    ▼
Java Consumer (写库成功后才提交 Offset, 失败重试)
    ▼
TimescaleDB (Hypertable, JDBC Batch + ON CONFLICT 幂等写入)

RustFS (S3 兼容) ◄── AWS SDK v2 上传/下载归档文件
    └─ 桶由 rustfs-bucket-init 一次性容器幂等创建
```

**可靠性边界**：MQTT QoS 1 + Kafka acks=all + 写库后提交 Offset = **at-least-once**。
重复消息由 TimescaleDB 唯一索引 `(event_id, event_timestamp)` 幂等去重，
**不是端到端 Exactly Once**。详见 [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md)。

## 文档

- [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md)：架构与可靠性边界
- [docs/CONFIGURATION.md](docs/CONFIGURATION.md)：配置参考（环境变量、端口、默认值）
- [docs/API_EXAMPLES.md](docs/API_EXAMPLES.md)：HTTP API 使用示例与运维排查

## 环境要求

- Java 25 + Node.js 24 + pnpm 10（已配置在 `mise.toml` 中，执行 `mise install` 一键安装工具链）
- Maven 3.9+（已配置仓库级 `.mvn/settings.xml` 阿里云镜像与 `.mvn/maven.config` 自动加载）
- npm/pnpm 镜像通过 `mise.toml` 的 `NPM_CONFIG_REGISTRY` 环境变量指定（npmmirror 国内镜像）
- Docker + Docker Compose（或 Podman + Podman Compose）

## Makefile 命令速查

| 命令 | 作用 |
|------|------|
| `make build` | 构建全部模块（跳过测试） |
| `make compile` | 快速编译验证（只编译不打包） |
| `make test` | 运行全部测试 |
| `make run` | 开发模式启动主应用（先 install 依赖模块再 `spring-boot:run`，自动加载 `.env`；可 `ARGS="--server.port=8080"` 传参） |
| `make infra` | 启动基础设施（首次自动从 `.env.example` 生成 `.env`） |
| `make infra-down` | 停止基础设施（保留数据卷） |
| `make simulate N=100 D=10 I=30` | 运行设备模拟器（台数/速率/时长） |
| `make kafka-check` | 查看 Kafka topic 列表与 `pulsepipe.events` 最新 offset（需主应用已启动创建 topic） |
| `make query-events LIMIT=10` | 查询 TimescaleDB 最近事件 |
| `make web-install` / `make web-dev` / `make web-build` | 安装 / 启动 / 构建数据大屏前端（`web/` 目录） |
| `make clean` | 清理构建产物 |

## 快速开始

### 1. 启动基础设施

```bash
make infra                  # docker compose up -d (EMQX/Kafka/TimescaleDB/RustFS)
# 首次运行自动从 .env.example 生成 .env，按需修改密码
```

包含的服务：

| 服务 | 端口 | 说明 |
|------|------|------|
| EMQX | 1883 / 18083 | MQTT Broker / Dashboard（admin/public，仅本机调试） |
| Kafka (KRaft) | 29092 | EXTERNAL listener，宿主机 Java 客户端使用 |
| TimescaleDB | 5432 | 库 pulsepipe，用户/密码见 .env |
| RustFS | 9000 / 9001 | S3 API / Web 控制台（凭据见 .env） |
| emqx-auth-init | - | 一次性容器：注册 MQTT 用户（幂等） |
| rustfs-bucket-init | - | 一次性容器：`rc bucket create --ignore-existing` 幂等建桶 |

### 2. 构建并启动 Java 服务（宿主机运行，不入容器）

```bash
make run    # 构建 + 加载 .env + spring-boot:run
# 注意：若 shell 环境已有 SERVER__PORT 之类变量，用 make run ARGS="--server.port=8080" 覆盖
```

启动后自动：连接 EMQX 并订阅 `device/+/telemetry` → 创建 `pulsepipe.events` Topic →
启动 Kafka 批量消费者 → 批量写入 TimescaleDB。

### 3. 模拟设备发送事件

```bash
# 1000 台设备, 每台每秒 10 条, 持续 60 秒
java -jar pulsepipe-simulator/target/pulsepipe-simulator-0.1.0-SNAPSHOT.jar \
  --devices 1000 --rate 10 --duration 60

# 或使用 Makefile（默认 100 台/10 条/30 秒）
make simulate N=100 D=10 I=30
```

模拟器输出真实连接数、发送成功/失败数（基于 Paho QoS1 回调统计）。

### 4. 验证链路

**健康与链路状态**：

```bash
curl http://localhost:9134/api/health
```

**Kafka 消息验证**：

```bash
make kafka-check
# 或直接查看 topic 增长
docker compose --env-file .env -f deploy/docker-compose.dev.yml exec kafka \
  kafka-get-offsets.sh --bootstrap-server localhost:9092 --topic pulsepipe.events --time latest
```

**TimescaleDB 查询**：

```bash
make query-events LIMIT=10
# 或
docker compose --env-file .env -f deploy/docker-compose.dev.yml exec timescaledb psql -U pulsepipe -d pulsepipe \
  -c "SELECT device_id, count(*) FROM pulsepipe_events GROUP BY device_id ORDER BY 1 LIMIT 10;"
```

**HTTP API 查询事件**：

```bash
# 按设备 + 时间窗查询（epoch 毫秒）
curl "http://localhost:9134/api/events?deviceId=sim-00001&startTime=1793600000000&endTime=1993600000000"
# 按 eventId 查询
curl http://localhost:9134/api/events/{eventId}
```

### 5. RustFS 文件测试

- Web 控制台：<http://localhost:9001>（Access Key / Secret Key 见 .env）
- Java 集成测试（需基础设施已启动）：

```bash
PULSEPIPE_INTEGRATION=true RUSTFS_ENDPOINT=http://localhost:9000 \
  RUSTFS_ACCESS_KEY=pulsepipe RUSTFS_SECRET_KEY=<your-secret> \
  mvn test -pl pulsepipe-storage -Dtest='StorageIntegrationTest#rustfsRoundTripUploadDownload' -am
```

## HTTP API

| 方法 | 路径 | 说明 |
|------|------|------|
| GET | `/api/health` | 各链路阶段状态与计数（MQTT/Kafka/DB/RustFS） |
| GET | `/api/dashboard/overview?windowMinutes=30` | 数据大屏聚合概览（健康状态、窗口统计、吞吐时序、设备排行、最新事件） |
| GET | `/api/events/{eventId}` | 按 eventId 查询 |
| GET | `/api/events?deviceId=&startTime=&endTime=&limit=` | 按设备 + 时间窗查询（`deviceId` 可省略，返回全局最新事件） |
| POST | `/api/events` | 管理侧注入事件（走 Kafka 管道，202 受理） |

HTTP 仅用于管理与查询，不作为事件接入协议。

### 接口文档

应用启动后可访问：

- knife4j-next UI：<http://localhost:9134/doc.html>
- OpenAPI JSON：<http://localhost:9134/v3/api-docs>

接口文档由 springdoc-openapi 3.2.0 提供，UI 使用 knife4j-next（knife4j 的 Boot 4 社区维护版，中文界面）。

## 数据可视化大屏（web）

仓库内置 Vue 3 + TypeScript + ECharts 深色实时数据大屏（前端工程在 `web/` 目录），包含吞吐趋势、管道链路拓扑健康、设备排行、温压态势、实时事件流与手动事件注入：

```bash
# 终端 1：启动基础设施 + 后端（默认 9134，已开启 CORS）
make infra
make run

# 终端 2：启动数据大屏（默认 5173，自动代理 /api 到 9134）
make web-install         # 首次安装前端依赖（mise install 已备好 Node 24 + pnpm）
make web-dev             # 或直接在 web/ 下执行 pnpm dev
```

浏览器访问 <http://localhost:5173>。如需指定后端地址，可在 `web/.env.local` 中设置 `VITE_API_BASE=http://localhost:9134`。

## 测试

```bash
mvn test    # 单元测试 + TimescaleDB 集成测试（Testcontainers, 需要 Docker）
```

覆盖：事件 JSON 编解码、有界队列丢弃与解析容错、Offset 提交时机与重试/毒丸策略、
Hypertable 校验、批量写入、重复消息幂等（Testcontainers 真库）、RustFS 往返校验（联调环境）。

## 项目结构

```text
pulsepipe/
├── pulsepipe-common/     # 统一事件模型、JSON 编解码、管道端口接口
├── pulsepipe-mqtt/       # MQTT 接入（Paho、自动重连、有界队列）
├── pulsepipe-kafka/      # Kafka 异步生产者、批量消费者（手动 Offset）
├── pulsepipe-storage/    # TimescaleDB 批量幂等写入、RustFS S3 访问
├── pulsepipe-api/        # Spring Boot 主应用 + HTTP API
├── pulsepipe-simulator/  # MQTT 设备模拟器
├── web/                  # Vue 3 + ECharts 实时数据可视化大屏（前端工程）
├── deploy/               # docker-compose.dev.yml + TimescaleDB 初始化 SQL
├── Makefile              # 构建、启停、模拟、验证快捷命令
└── docs/                 # 架构与可靠性边界说明
```

## Docker / Podman 兼容说明

- 绑定挂载使用 `:z`（SELinux 重新标记）。
- RustFS 命名卷使用 `:U`（Podman 自动处理卷目录属主；Docker Compose 亦支持该选项）。
- 所有服务通过内部网络以服务名互访；宿主机访问使用映射端口。
