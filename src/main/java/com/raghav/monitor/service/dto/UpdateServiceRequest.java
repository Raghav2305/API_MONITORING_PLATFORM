package com.raghav.monitor.service.dto;

import jakarta.validation.constraints.Email;

public record UpdateServiceRequest(
        String name,
        String baseUrl,

        @Email(message = "Owner email must be a valid email address")
        String ownerEmail,

        Boolean active
) {}
