package com.raghav.monitor.service.dto;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import org.springframework.scheduling.support.CronExpression;

import java.time.LocalDateTime;

public record MonitoringConfigRequest(
        @NotBlank(message = "Cron expression is required")
        @Size(max = 100) String cronExpr,

        @Positive(message = "Timeout must be a positive number in milliseconds")
        Integer timeoutMs,

        Integer expectedStatusCode,

        String alertEmail,

        Double minUptimePct
) {
    @JsonIgnore
    @AssertTrue(message = "Use a valid Spring cron expression with a future execution time")
    public boolean isCronValid() {
        if (cronExpr == null || cronExpr.isBlank()) return true; // handled by @NotBlank
        try {
            return CronExpression.parse(cronExpr).next(LocalDateTime.now()) != null;
        } catch (IllegalArgumentException ex) {
            return false;
        }
    }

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
