package com.pulsepipe.api.dashboard;

import com.pulsepipe.api.health.PipelineHealth;
import com.pulsepipe.api.vo.DashboardOverview;
import com.pulsepipe.common.model.Event;
import com.pulsepipe.storage.db.TimescaleEventRepository;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class DashboardServiceTest {

    @Test
    void overviewFillsMissingBucketsWithZeroAndComputesRate() {
        TimescaleEventRepository repo = mock(TimescaleEventRepository.class);
        PipelineHealth health = new PipelineHealth();
        health.setStatus("UP");

        when(repo.findWindowStats(anyLong()))
                .thenReturn(new TimescaleEventRepository.WindowStats(600, 5, 25.5, 101.2));
        when(repo.countAll()).thenReturn(12_000L);
        when(repo.findThroughputBuckets(anyLong(), anyLong()))
                .thenReturn(List.of(new TimescaleEventRepository.BucketCount(bucketAlignedToMinute(), 10, 2)));
        when(repo.findTopDevices(anyLong(), anyInt()))
                .thenReturn(List.of(new TimescaleEventRepository.DeviceRank("dev-1", 100, 123L, 26.0)));
        when(repo.findEventTypeCounts(anyLong()))
                .thenReturn(List.of(new TimescaleEventRepository.EventTypeCount("telemetry", 600)));
        when(repo.findByDeviceAndTimeRange(eq(null), eq(null), eq(null), anyInt()))
                .thenReturn(List.of(new Event("3fa85f64-5717-4562-b3fc-2c963f66afa6", "dev-1", "telemetry", 123L, Map.of())));

        DashboardOverview view = new DashboardService(repo, () -> health).overview(15);

        assertEquals(600, view.stats().totalEvents());
        assertEquals(12_000, view.stats().allTimeEvents());
        assertEquals(0.67, view.stats().eventsPerSecond(), 0.01);
        assertEquals(health, view.health());
        // 起始时间向下对齐到 30s 桶，首尾包含当前桶，桶数为 30 或 31，时间轴单调连续
        int size = view.throughput().size();
        org.junit.jupiter.api.Assertions.assertTrue(size == 30 || size == 31);
        for (int i = 1; i < size; i++) {
            assertEquals(30_000L, view.throughput().get(i).bucket() - view.throughput().get(i - 1).bucket());
        }
        assertEquals(1, view.topDevices().size());
        assertEquals(1, view.eventTypes().size());
        assertEquals(1, view.recentEvents().size());
    }

    @Test
    void invalidWindowIsRejected() {
        DashboardService service = new DashboardService(mock(TimescaleEventRepository.class), PipelineHealth::new);
        assertThrows(IllegalArgumentException.class, () -> service.overview(0));
        assertThrows(IllegalArgumentException.class, () -> service.overview(1441));
    }

    private static long bucketAlignedToMinute() {
        long nowSec = System.currentTimeMillis() / 1_000L;
        long bucketSec = (nowSec / 30) * 30;
        return bucketSec * 1_000L;
    }
}
