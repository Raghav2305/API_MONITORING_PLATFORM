package com.raghav.monitor.service.dto;

import com.raghav.monitor.service.MonitoringConfig;

public record MonitoringConfigResponse(
        Long id,
        Long serviceId,
        String cronExpr,
        int timeoutMs,
        int expectedStatusCode,
        String alertEmail,
        double minUptimePct
) {
    public static MonitoringConfigResponse from(MonitoringConfig config) {
        return new MonitoringConfigResponse(
                config.getId(),
                config.getRegisteredService().getId(),
                config.getCronExpr(),
                config.getTimeoutMs(),
                config.getExpectedStatusCode(),
                config.getAlertEmail(),
                config.getMinUptimePct()
        );
    }
}
