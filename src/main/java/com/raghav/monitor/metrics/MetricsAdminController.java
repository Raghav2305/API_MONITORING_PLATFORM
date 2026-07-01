package com.raghav.monitor.metrics;

import com.raghav.monitor.common.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/metrics/admin")
@RequiredArgsConstructor
@Tag(name = "Metrics Admin", description = "Admin-only operations for metrics aggregation")
public class MetricsAdminController {

    private final MetricsAggregationJob aggregationJob;

    @PostMapping("/aggregate/daily")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Manually trigger daily aggregation for the previous day")
    public ResponseEntity<ApiResponse<String>> triggerDaily() {
        aggregationJob.aggregateDaily();
        return ResponseEntity.ok(ApiResponse.ok("Daily aggregation complete"));
    }

    @PostMapping("/aggregate/hourly")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Manually trigger hourly aggregation for the previous hour")
    public ResponseEntity<ApiResponse<String>> triggerHourly() {
        aggregationJob.aggregateHourly();
        return ResponseEntity.ok(ApiResponse.ok("Hourly aggregation complete"));
    }
}
