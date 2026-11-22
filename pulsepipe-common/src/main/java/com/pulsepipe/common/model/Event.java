package com.pulsepipe.common.model;

import java.util.Map;
import java.util.UUID;

/**
 * Unified event model exchanged across the whole pipeline.
 *
 * Wire format (JSON):
 * <pre>
 * {
 *   "eventId": "uuid",
 *   "deviceId": "device-001",
 *   "eventType": "telemetry",
 *   "timestamp": 1793600000000,
 *   "payload": { "temperature": 26.5, "pressure": 101.2 }
 * }
 * </pre>
 */
public record Event(
        String eventId,
        String deviceId,
        String eventType,
        long timestamp,
        Map<String, Object> payload) {

    public static final String EVENT_TYPE_TELEMETRY = "telemetry";

    public Event {
        // eventId 对应数据库 UUID 列与幂等键，在模型边界统一校验，
        // 避免非法 ID 进入 Kafka 后在写库批次中触发毒丸重试、丢弃整批事件。
        // （读取侧 event_id 来自 UUID 列，必然合法，不会影响历史数据查询。）
        if (eventId == null || eventId.isBlank()) {
            throw new IllegalArgumentException("eventId 不能为空");
        }
        try {
            UUID.fromString(eventId);
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("eventId 必须是 UUID: " + eventId, e);
        }
    }
}
