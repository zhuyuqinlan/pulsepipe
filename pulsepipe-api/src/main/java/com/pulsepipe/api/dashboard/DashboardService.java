package com.pulsepipe.api.dashboard;

import com.pulsepipe.api.health.PipelineHealth;
import com.pulsepipe.api.vo.DashboardOverview;
import com.pulsepipe.storage.db.TimescaleEventRepository;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 组装数据大屏聚合视图。所有统计均基于 TimescaleDB 实时 SQL 聚合，
 * 空时间桶在内存中按 0 补齐，保证趋势图时间轴连续。
 */
@Service
public class DashboardService {

    private static final int RECENT_EVENTS_LIMIT = 20;
    private static final int TOP_DEVICES_LIMIT = 10;

    private final TimescaleEventRepository repository;
    private final java.util.function.Supplier<PipelineHealth> healthSupplier;

    public DashboardService(TimescaleEventRepository repository,
                            java.util.function.Supplier<PipelineHealth> healthSupplier) {
        this.repository = repository;
        this.healthSupplier = healthSupplier;
    }

    public DashboardOverview overview(int windowMinutes) {
        if (windowMinutes < 1 || windowMinutes > 1_440) {
            throw new IllegalArgumentException("windowMinutes 必须在 1..1440 之间");
        }
        long now = System.currentTimeMillis();
        long start = now - windowMinutes * 60_000L;

        TimescaleEventRepository.WindowStats rawStats = repository.findWindowStats(start);
        double windowSeconds = windowMinutes * 60.0;
        double eps = Math.round(rawStats.totalEvents() / windowSeconds * 100.0) / 100.0;

        long bucketSeconds = bucketSecondsFor(windowMinutes);
        long firstBucket = (start / 1_000L / bucketSeconds) * bucketSeconds * 1_000L;
        Map<Long, TimescaleEventRepository.BucketCount> bucketMap =
                repository.findThroughputBuckets(start, bucketSeconds).stream()
                        .collect(Collectors.toMap(TimescaleEventRepository.BucketCount::bucket, Function.identity(), (a, b) -> a));

        List<DashboardOverview.ThroughputPoint> throughput = new ArrayList<>();
        for (long b = firstBucket; b <= now; b += bucketSeconds * 1_000L) {
            TimescaleEventRepository.BucketCount bc = bucketMap.get(b);
            throughput.add(new DashboardOverview.ThroughputPoint(
                    b, bc == null ? 0 : bc.count(), bc == null ? 0 : bc.deviceCount()));
        }

        PipelineHealth health = healthSupplier.get();
        return new DashboardOverview(
                now,
                windowMinutes,
                health,
                new DashboardOverview.WindowStats(
                        rawStats.totalEvents(),
                        repository.countAll(),
                        rawStats.activeDevices(),
                        rawStats.avgTemperature(),
                        rawStats.avgPressure(),
                        eps),
                throughput,
                repository.findTopDevices(start, TOP_DEVICES_LIMIT).stream()
                        .map(d -> new DashboardOverview.DeviceRankItem(d.deviceId(), d.count(), d.lastSeen(), d.avgTemperature()))
                        .toList(),
                repository.findEventTypeCounts(start).stream()
                        .map(e -> new DashboardOverview.EventTypeStat(e.eventType(), e.count()))
                        .toList(),
                repository.findByDeviceAndTimeRange(null, null, null, RECENT_EVENTS_LIMIT));
    }

    private static long bucketSecondsFor(int windowMinutes) {
        if (windowMinutes <= 15) {
            return 30;
        }
        if (windowMinutes <= 30) {
            return 60;
        }
        if (windowMinutes <= 60) {
            return 120;
        }
        return 600;
    }
}
