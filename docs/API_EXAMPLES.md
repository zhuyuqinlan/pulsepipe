# API 使用示例

应用启动后（默认端口 9134），接口文档 UI：`http://localhost:9134/doc.html`（knife4j-next，中文界面），OpenAPI JSON：`/v3/api-docs`。

HTTP API 仅用于**管理/查询**，生产数据接入协议是 MQTT（`device/{deviceId}/telemetry`）。

## 健康检查

```bash
curl http://localhost:9134/api/health
```

```json
{
  "status": "UP",
  "mqtt": { "connected": true, "messagesReceived": 1200, "parseErrors": 0,
            "enqueued": 1200, "queueDropped": 0, "published": 1200,
            "publishErrors": 0, "queueSize": 0 },
  "kafkaProducer": { "sent": 1200, "failed": 0 },
  "kafkaConsumer": { "batchesProcessed": 12, "eventsProcessed": 1200,
                     "malformed": 0, "retries": 0, "droppedBatches": 0 },
  "database": "UP",
  "rustfs": { "status": "UP", "endpoint": "http://localhost:9000", "bucket": "pulsepipe" }
}
```

- `status`：DB 或 MQTT 断连时为 `DEGRADED`。
- `rustfs.status`：`NOT_CONFIGURED`（凭据缺失）/ `UP` / `BUCKET_MISSING` / `DOWN`。
- `mqtt.queueDropped` > 0 说明 Kafka 侧背压导致事件被丢弃；`kafkaConsumer.droppedBatches` > 0 说明有批次写库耗尽重试后被丢弃——两者都是数据丢失信号，应告警。

## 注入事件（管理侧）

`POST /api/events`，走 Kafka 管道（与 MQTT 接入同一链路，at-least-once，消费端幂等去重）。返回 `202`。

```bash
curl -X POST http://localhost:9134/api/events \
  -H 'Content-Type: application/json' \
  -d '{"deviceId": "device-001", "payload": {"temperature": 26.5}}'
```

字段说明：
- `deviceId` 必填（缺失返回 400）。
- `eventId`（UUID）、`timestamp`（毫秒）、`eventType`、`payload` 可缺省，服务端自动补齐（eventType 缺省为 `telemetry`）。

响应回显补齐后的完整事件。

## 按 ID 查询

```bash
curl http://localhost:9134/api/events/{eventId}
```

返回该 eventId 的全部记录（数组）——at-least-once 下同一条事件理论上可能写入多条不同 timestamp 的记录；不存在返回 404。

## 按设备与时间范围查询

```bash
curl 'http://localhost:9134/api/events?deviceId=device-001&startTime=1793600000000&endTime=1793600600000&limit=100'
```

- `deviceId` 可选（省略时返回全局最新事件）；`startTime`/`endTime` 为毫秒时间戳（可选）；`limit` 1–10000，默认 100，越界返回 400。
- 结果按时间倒序。

## 数据大屏聚合概览

```bash
curl 'http://localhost:9134/api/dashboard/overview?windowMinutes=30'
```

- `windowMinutes` 可选，范围 1–1440，默认 30，越界返回 400。
- 返回单次聚合快照：`health`（同 `/api/health`）、`stats`（`totalEvents` / `allTimeEvents` / `activeDevices` / `avgTemperature` / `avgPressure` / `eventsPerSecond`）、`throughput`（补齐空桶的时间序列，含 `bucket` / `count` / `deviceCount`）、`topDevices`（前 10 活跃设备）、`eventTypes`（事件类型分布）、`recentEvents`（最新 20 条事件）。

## 运维排查

```bash
make kafka-check              # topic 列表与 pulsepipe.events 最新 offset
make query-events LIMIT=10    # 直接查 TimescaleDB 最近事件
```
