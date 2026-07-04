package com.raghav.monitor.auth.dto;

public record AuthResponse(
        String accessToken,
        String refreshToken,
        String username,
        String role,
        long expiresInMs
) {}
