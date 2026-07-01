package com.raghav.monitor.metrics.dto;

import com.raghav.monitor.metrics.PeriodType;
import com.raghav.monitor.metrics.ServiceMetricsSummary;

import java.time.LocalDateTime;

public record MetricsSummaryResponse(
        Long id,
        Long serviceId,
        PeriodType periodType,
        Double avgResponseMs,
        Double uptimePct,
        Integer totalChecks,
        Integer failureCount,
        LocalDateTime periodStart
) {
    public static MetricsSummaryResponse from(ServiceMetricsSummary s) {
        return new MetricsSummaryResponse(
                s.getId(),
                s.getService().getId(),
                s.getPeriodType(),
                s.getAvgResponseMs(),
                s.getUptimePct(),
                s.getTotalChecks(),
                s.getFailureCount(),
                s.getPeriodStart()
        );
    }
}
