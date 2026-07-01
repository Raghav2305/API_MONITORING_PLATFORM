package com.raghav.monitor.alert.dto;

import com.raghav.monitor.alert.AlertLog;
import com.raghav.monitor.alert.AlertType;

import java.time.LocalDateTime;

public record AlertLogResponse(
        Long id,
        Long serviceId,
        AlertType alertType,
        LocalDateTime triggeredAt,
        LocalDateTime resolvedAt,
        String notifiedEmail,
        boolean resolved
) {
    public static AlertLogResponse from(AlertLog alert) {
        return new AlertLogResponse(
                alert.getId(),
                alert.getService().getId(),
                alert.getAlertType(),
                alert.getTriggeredAt(),
                alert.getResolvedAt(),
                alert.getNotifiedEmail(),
                alert.isResolved()
        );
    }
}
