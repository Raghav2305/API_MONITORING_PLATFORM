package com.raghav.monitor.auth.dto;

public record AuthResponse(
        String token,
        String username,
        String role,
        long expiresInMs
) {}
