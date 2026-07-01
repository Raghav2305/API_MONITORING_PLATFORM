package com.raghav.monitor.engine.dto;

import com.raghav.monitor.engine.HealthCheckResult;
import com.raghav.monitor.engine.HealthCheckStatus;

import java.time.LocalDateTime;

public record HealthCheckResultResponse(
        Long id,
        Long serviceId,
        HealthCheckStatus status,
        Long responseTimeMs,
        Integer httpStatus,
        LocalDateTime checkedAt
) {
    public static HealthCheckResultResponse from(HealthCheckResult result) {
        return new HealthCheckResultResponse(
                result.getId(),
                result.getService().getId(),
                result.getStatus(),
                result.getResponseTimeMs(),
                result.getHttpStatus(),
                result.getCheckedAt()
        );
    }
}
