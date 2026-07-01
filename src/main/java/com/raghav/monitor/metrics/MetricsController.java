package com.raghav.monitor.metrics;

import com.raghav.monitor.common.ApiResponse;
import com.raghav.monitor.engine.dto.HealthCheckResultResponse;
import com.raghav.monitor.metrics.dto.DashboardEntryResponse;
import com.raghav.monitor.metrics.dto.MetricsSummaryResponse;
import com.raghav.monitor.metrics.dto.UptimeResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.List;

@RestController
@RequestMapping("/api/metrics")
@RequiredArgsConstructor
@Tag(name = "Metrics", description = "Aggregated metrics and analytics per service")
public class MetricsController {

    private final MetricsService metricsService;

    @GetMapping("/{serviceId}/history")
    @PreAuthorize("hasAnyRole('ADMIN', 'VIEWER')")
    @Operation(summary = "Raw health check results in a time range (defaults: last 24h)")
    public ResponseEntity<ApiResponse<List<HealthCheckResultResponse>>> history(
            @PathVariable Long serviceId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime to) {

        LocalDateTime effectiveTo = to != null ? to : LocalDateTime.now();
        LocalDateTime effectiveFrom = from != null ? from : effectiveTo.minusHours(24);

        List<HealthCheckResultResponse> results = metricsService
                .getHistory(serviceId, effectiveFrom, effectiveTo)
                .stream()
                .map(HealthCheckResultResponse::from)
                .toList();

        return ResponseEntity.ok(ApiResponse.ok(results));
    }

    @GetMapping("/{serviceId}/summary")
    @PreAuthorize("hasAnyRole('ADMIN', 'VIEWER')")
    @Operation(summary = "Aggregated period summaries for a service")
    public ResponseEntity<ApiResponse<List<MetricsSummaryResponse>>> summary(
            @PathVariable Long serviceId,
            @RequestParam(defaultValue = "DAILY") PeriodType periodType) {
        return ResponseEntity.ok(ApiResponse.ok(metricsService.getSummaryHistory(serviceId, periodType)));
    }

    @GetMapping("/{serviceId}/uptime")
    @PreAuthorize("hasAnyRole('ADMIN', 'VIEWER')")
    @Operation(summary = "Uptime percentage computed from raw results over the last N days")
    public ResponseEntity<ApiResponse<UptimeResponse>> uptime(
            @PathVariable Long serviceId,
            @RequestParam(defaultValue = "30") int days) {
        return ResponseEntity.ok(ApiResponse.ok(metricsService.getUptime(serviceId, days)));
    }

    @GetMapping("/dashboard")
    @PreAuthorize("hasAnyRole('ADMIN', 'VIEWER')")
    @Operation(summary = "Overview of all services with latest status and metrics (cached 60s)")
    public ResponseEntity<ApiResponse<List<DashboardEntryResponse>>> dashboard() {
        return ResponseEntity.ok(ApiResponse.ok(metricsService.getDashboard()));
    }
}
