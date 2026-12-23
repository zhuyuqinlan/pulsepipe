package com.pulsepipe.storage.db;

import com.pulsepipe.common.json.EventJson;
import com.pulsepipe.common.model.Event;
import com.pulsepipe.common.pipeline.EventBatchHandler;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * TimescaleDB event repository.
 *
 * <p>Idempotency: the hypertable is partitioned by {@code event_timestamp}, so
 * a unique index must include the partition column. We use
 * {@code UNIQUE (event_id, event_timestamp)} and {@code ON CONFLICT DO
 * NOTHING} — replayed events (MQTT QoS1 redelivery, Kafka redelivery after
 * crash-before-commit) never create duplicate rows.</p>
 *
 * <p>Writes use a single JDBC batch per call — never row-by-row round trips.</p>
 */
public class TimescaleEventRepository implements EventBatchHandler {

    private static final Logger log = LoggerFactory.getLogger(TimescaleEventRepository.class);

    private static final String INSERT_SQL = """
            INSERT INTO pulsepipe_events
                (event_id, device_id, event_type, event_timestamp, payload, created_at)
            VALUES (?, ?, ?, ?, ?::jsonb, now())
            ON CONFLICT (event_id, event_timestamp) DO NOTHING
            """;

    private final JdbcTemplate jdbc;

    public TimescaleEventRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public int handleBatch(List<Event> events) {
        if (events == null || events.isEmpty()) {
            return 0;
        }
        int[][] results = jdbc.batchUpdate(INSERT_SQL, events, 1_000, (ps, event) -> {
            ps.setObject(1, UUID.fromString(event.eventId()));
            ps.setString(2, event.deviceId());
            ps.setString(3, event.eventType() == null ? Event.EVENT_TYPE_TELEMETRY : event.eventType());
            ps.setTimestamp(4, new Timestamp(event.timestamp()));
            ps.setString(5, EventJson.serializePayload(event.payload()));
        });
        int inserted = 0;
        for (int[] batchResult : results) {
            for (int r : batchResult) {
                // SUCCESS_NO_INFO (-2) counts as inserted: driver ran the batch
                // without per-statement update counts.
                if (r > 0 || r == Statement.SUCCESS_NO_INFO) {
                    inserted++;
                }
            }
        }
        log.debug("Persisted batch of {} events ({} new rows)", events.size(), inserted);
        return inserted;
    }

    /** Look up all rows sharing an eventId (normally 0..1). */
    public List<Event> findByEventId(UUID eventId) {
        return jdbc.query(
                "SELECT event_id, device_id, event_type, event_timestamp, payload FROM pulsepipe_events WHERE event_id = ? ORDER BY event_timestamp DESC LIMIT 10",
                (rs, i) -> mapRow(rs),
                eventId);
    }

    /** Time-window query. deviceId 为空时查询全部设备；Timestamps are epoch millis. */
    public List<Event> findByDeviceAndTimeRange(String deviceId, Long startTime, Long endTime, int limit) {
        StringBuilder sql = new StringBuilder(
                "SELECT event_id, device_id, event_type, event_timestamp, payload FROM pulsepipe_events WHERE 1 = 1");
        List<Object> args = new ArrayList<>();
        if (deviceId != null && !deviceId.isBlank()) {
            sql.append(" AND device_id = ?");
            args.add(deviceId);
        }
        if (startTime != null) {
            sql.append(" AND event_timestamp >= ?");
            args.add(new Timestamp(startTime));
        }
        if (endTime != null) {
            sql.append(" AND event_timestamp <= ?");
            args.add(new Timestamp(endTime));
        }
        sql.append(" ORDER BY event_timestamp DESC LIMIT ?");
        args.add(Math.min(Math.max(limit, 1), 10_000));
        return jdbc.query(sql.toString(), (rs, i) -> mapRow(rs), args.toArray());
    }

    // 数值提取前先用正则校验，避免非数值 payload 导致 ::double precision 转换异常拖垮整个聚合查询
    private static final String AVG_TEMP_SQL =
            "AVG(CASE WHEN payload->>'temperature' ~ '^-?[0-9]+(\\.[0-9]+)?$' THEN (payload->>'temperature')::double precision END)";
    private static final String AVG_PRESSURE_SQL =
            "AVG(CASE WHEN payload->>'pressure' ~ '^-?[0-9]+(\\.[0-9]+)?$' THEN (payload->>'pressure')::double precision END)";

    /** 窗口聚合概览：事件总量、活跃设备数、平均温度与平均压力。 */
    public WindowStats findWindowStats(long startTimeMillis) {
        return jdbc.queryForObject(
                "SELECT count(*) AS total, count(DISTINCT device_id) AS devices, "
                        + AVG_TEMP_SQL + " AS avg_temp, " + AVG_PRESSURE_SQL + " AS avg_pressure "
                        + "FROM pulsepipe_events WHERE event_timestamp >= ?",
                (rs, i) -> new WindowStats(
                        rs.getLong("total"),
                        rs.getLong("devices"),
                        getNullableDouble(rs, "avg_temp"),
                        getNullableDouble(rs, "avg_pressure")),
                new Timestamp(startTimeMillis));
    }

    /** 按固定秒数分桶统计窗口内吞吐与活跃设备数，返回原始非空桶（由上层补齐空桶）。 */
    public List<BucketCount> findThroughputBuckets(long startTimeMillis, long bucketSeconds) {
        return jdbc.query(
                "SELECT floor(extract(epoch from event_timestamp) / ?) * ? AS bucket_sec, "
                        + "count(*) AS cnt, count(DISTINCT device_id) AS devices "
                        + "FROM pulsepipe_events WHERE event_timestamp >= ? GROUP BY 1 ORDER BY 1",
                (rs, i) -> new BucketCount(
                        rs.getLong("bucket_sec") * 1_000L,
                        rs.getLong("cnt"),
                        rs.getLong("devices")),
                bucketSeconds, bucketSeconds, new Timestamp(startTimeMillis));
    }

    /** 窗口内活跃设备排行（按事件量降序）。 */
    public List<DeviceRank> findTopDevices(long startTimeMillis, int limit) {
        return jdbc.query(
                "SELECT device_id, count(*) AS cnt, max(event_timestamp) AS last_seen, " + AVG_TEMP_SQL + " AS avg_temp "
                        + "FROM pulsepipe_events WHERE event_timestamp >= ? GROUP BY device_id ORDER BY cnt DESC, device_id LIMIT ?",
                (rs, i) -> new DeviceRank(
                        rs.getString("device_id"),
                        rs.getLong("cnt"),
                        rs.getTimestamp("last_seen").getTime(),
                        getNullableDouble(rs, "avg_temp")),
                new Timestamp(startTimeMillis), Math.min(Math.max(limit, 1), 100));
    }

    /** 窗口内事件类型分布。 */
    public List<EventTypeCount> findEventTypeCounts(long startTimeMillis) {
        return jdbc.query(
                "SELECT event_type, count(*) AS cnt FROM pulsepipe_events WHERE event_timestamp >= ? "
                        + "GROUP BY event_type ORDER BY cnt DESC, event_type",
                (rs, i) -> new EventTypeCount(rs.getString("event_type"), rs.getLong("cnt")),
                new Timestamp(startTimeMillis));
    }

    private static Double getNullableDouble(ResultSet rs, String column) throws SQLException {
        double value = rs.getDouble(column);
        return rs.wasNull() ? null : value;
    }

    public record WindowStats(long totalEvents, long activeDevices, Double avgTemperature, Double avgPressure) {
    }

    public record BucketCount(long bucket, long count, long deviceCount) {
    }

    public record DeviceRank(String deviceId, long count, long lastSeen, Double avgTemperature) {
    }

    public record EventTypeCount(String eventType, long count) {
    }

    public long countAll() {
        Long count = jdbc.queryForObject("SELECT count(*) FROM pulsepipe_events", Long.class);
        return count == null ? 0 : count;
    }

    public boolean dbHealthy() {
        try {
            jdbc.queryForObject("SELECT 1", Integer.class);
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    private Event mapRow(ResultSet rs) throws SQLException {
        return new Event(
                rs.getString("event_id"),
                rs.getString("device_id"),
                rs.getString("event_type"),
                rs.getTimestamp("event_timestamp").getTime(),
                EventJson.toMap(rs.getString("payload")));
    }
}
