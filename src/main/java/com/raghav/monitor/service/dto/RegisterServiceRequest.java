package com.raghav.monitor.service.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

public record RegisterServiceRequest(
        @NotBlank(message = "Service name is required")
        String name,

        @NotBlank(message = "Base URL is required")
        String baseUrl,

        @NotBlank(message = "Owner email is required")
        @Email(message = "Owner email must be a valid email address")
        String ownerEmail,

        @Valid
        MonitoringConfigRequest monitoringConfig
) {}
