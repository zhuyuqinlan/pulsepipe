package com.pulsepipe.api.web;

import com.pulsepipe.api.dashboard.DashboardService;
import com.pulsepipe.api.vo.DashboardOverview;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 前端数据大屏聚合接口。
 */
@Tag(name = "数据大屏", description = "面向可视化大屏的聚合统计与链路快照")
@RestController
@RequestMapping("/api/dashboard")
public class DashboardController {

    private final DashboardService dashboardService;

    public DashboardController(DashboardService dashboardService) {
        this.dashboardService = dashboardService;
    }

    @Operation(summary = "大屏聚合概览",
            description = "返回链路健康状态、指定时间窗内事件总量/活跃设备/均温均压、吞吐时序、设备排行、事件类型分布与最新 20 条事件")
    @GetMapping("/overview")
    public ResponseEntity<DashboardOverview> overview(
            @Parameter(description = "统计时间窗（分钟），范围 1-1440，默认 30")
            @RequestParam(defaultValue = "30") int windowMinutes) {
        try {
            return ResponseEntity.ok(dashboardService.overview(windowMinutes));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().build();
        }
    }
}
