package com.raghav.monitor.service.dto;

import com.raghav.monitor.service.RegisteredService;

import java.time.LocalDateTime;

public record ServiceResponse(
        Long id,
        String name,
        String baseUrl,
        String ownerEmail,
        boolean active,
        LocalDateTime createdAt,
        MonitoringConfigResponse monitoringConfig
) {
    public static ServiceResponse from(RegisteredService service) {
        MonitoringConfigResponse configResponse = service.getMonitoringConfig() != null
                ? MonitoringConfigResponse.from(service.getMonitoringConfig())
                : null;

        return new ServiceResponse(
                service.getId(),
                service.getName(),
                service.getBaseUrl(),
                service.getOwnerEmail(),
                service.isActive(),
                service.getCreatedAt(),
                configResponse
        );
    }
}
