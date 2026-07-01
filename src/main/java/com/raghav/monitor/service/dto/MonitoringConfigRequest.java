package com.raghav.monitor.service.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;

public record MonitoringConfigRequest(
        @NotBlank(message = "Cron expression is required")
        String cronExpr,

        @Positive(message = "Timeout must be a positive number in milliseconds")
        Integer timeoutMs,

        Integer expectedStatusCode,

        String alertEmail,

        Double minUptimePct
) {
    public int resolvedTimeoutMs() {
        return timeoutMs != null ? timeoutMs : 5000;
    }

    public int resolvedExpectedStatusCode() {
        return expectedStatusCode != null ? expectedStatusCode : 200;
    }

    public double resolvedMinUptimePct() {
        return minUptimePct != null ? minUptimePct : 95.0;
    }
}
