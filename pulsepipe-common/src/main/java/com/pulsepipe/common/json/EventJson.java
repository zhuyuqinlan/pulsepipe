package com.pulsepipe.common.json;

import com.pulsepipe.common.model.Event;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

import java.util.Map;

/**
 * JSON codec for the unified event model. Kept dependency-light so that every
 * module (including the simulator) can reuse it.
 */
public final class EventJson {

    // Jackson 3 推荐通过 builder 构建不可变 mapper（直接 new ObjectMapper 仍可用但非推荐写法）
    private static final JsonMapper MAPPER = JsonMapper.builder().build();

    private EventJson() {
    }

    public static String serialize(Event event) {
        try {
            return MAPPER.writeValueAsString(event);
        } catch (Exception e) {
            // event 可能为 null，不能直接解引用 eventId
            throw new IllegalArgumentException("Failed to serialize event payload", e);
        }
    }

    public static Event deserialize(String json) {
        Event event;
        try {
            event = MAPPER.readValue(json, Event.class);
        } catch (Exception e) {
            throw new IllegalArgumentException("Failed to deserialize event payload: " + e.getMessage(), e);
        }
        // JSON 字面量 null 会返回 null，调用方无法处理，显式抛出
        if (event == null) {
            throw new IllegalArgumentException("Failed to deserialize event payload: JSON null");
        }
        return event;
    }

    public static Map<String, Object> toMap(String json) {
        Map<String, Object> map;
        try {
            map = MAPPER.readValue(json, new TypeReference<>() {
            });
        } catch (Exception e) {
            throw new IllegalArgumentException("Failed to parse JSON object: " + e.getMessage(), e);
        }
        // JSON 字面量 null 会返回 null，显式抛出
        if (map == null) {
            throw new IllegalArgumentException("Failed to parse JSON object: JSON null");
        }
        return map;
    }

    /** Serialize only the payload map (used for the JSONB column). */
    public static String serializePayload(Map<String, Object> payload) {
        try {
            return MAPPER.writeValueAsString(payload == null ? Map.of() : payload);
        } catch (Exception e) {
            throw new IllegalArgumentException("Failed to serialize payload", e);
        }
    }
}
