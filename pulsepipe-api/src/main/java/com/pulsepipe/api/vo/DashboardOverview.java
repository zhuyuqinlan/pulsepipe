package com.pulsepipe.api.vo;

import com.pulsepipe.api.health.PipelineHealth;
import com.pulsepipe.common.model.Event;

import java.util.List;

/**
 * 数据大屏聚合快照，一次请求返回健康状态、窗口统计、吞吐时序、设备排行与最新事件，
 * 避免大屏前端并发打多个统计 SQL 造成高频查询压力。
 */
public record DashboardOverview(
        long timestamp,
        int windowMinutes,
        PipelineHealth health,
        WindowStats stats,
        List<ThroughputPoint> throughput,
        List<DeviceRankItem> topDevices,
        List<EventTypeStat> eventTypes,
        List<Event> recentEvents) {

    public record WindowStats(
            long totalEvents,
            long allTimeEvents,
            long activeDevices,
            Double avgTemperature,
            Double avgPressure,
            double eventsPerSecond) {
    }

    public record ThroughputPoint(long bucket, long count, long deviceCount) {
    }

    public record DeviceRankItem(String deviceId, long count, long lastSeen, Double avgTemperature) {
    }

    public record EventTypeStat(String eventType, long count) {
    }
}
