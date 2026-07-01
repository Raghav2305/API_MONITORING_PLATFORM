package com.raghav.monitor.metrics.dto;

import com.raghav.monitor.engine.HealthCheckStatus;

import java.time.LocalDateTime;

public record DashboardEntryResponse(
        Long serviceId,
        String serviceName,
        HealthCheckStatus latestStatus,
        LocalDateTime lastCheckedAt,
        Double avgResponseMs,
        Double uptimePct
) {}
