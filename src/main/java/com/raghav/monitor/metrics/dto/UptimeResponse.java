package com.raghav.monitor.metrics.dto;

public record UptimeResponse(
        Long serviceId,
        long totalChecks,
        long failureCount,
        double uptimePct,
        int windowDays
) {}
