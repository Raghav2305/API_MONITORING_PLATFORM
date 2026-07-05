package com.raghav.monitor.auth.dto;

import com.raghav.monitor.auth.User;

public record UserResponse(Long id, String username, String email, String role, boolean active) {

    public static UserResponse from(User user) {
        return new UserResponse(user.getId(), user.getUsername(), user.getEmail(), user.getRole().name(), user.isActive());
    }
}
