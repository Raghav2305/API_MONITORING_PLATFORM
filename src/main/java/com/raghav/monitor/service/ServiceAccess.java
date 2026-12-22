package com.raghav.monitor.service;

import com.raghav.monitor.auth.Role;
import com.raghav.monitor.auth.User;
import com.raghav.monitor.auth.UserRepository;
import com.raghav.monitor.common.ResourceNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;

/** Ownership policy for user requests. Background polling and aggregation have no caller. */
@Component
@RequiredArgsConstructor
public class ServiceAccess {
    private final RegisteredServiceRepository services;
    private final UserRepository users;

    public User currentUser() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated() || auth instanceof AnonymousAuthenticationToken) {
            throw new AccessDeniedException("Authentication required");
        }
        return users.findByUsername(auth.getName()).filter(User::isActive)
                .orElseThrow(() -> new AccessDeniedException("Active account required"));
    }

    public Optional<RegisteredService> findVisible(Long id) {
        User caller = currentUser();
        return caller.getRole() == Role.ADMIN
                ? services.findById(id)
                : services.findByIdAndOwnerId(id, caller.getId());
    }

    public RegisteredService require(Long id) {
        return findVisible(id).orElseThrow(() -> new ResourceNotFoundException("Service", id));
    }

    public List<RegisteredService> listVisible() {
        User caller = currentUser();
        return caller.getRole() == Role.ADMIN
                ? services.findAllByOrderByIdAsc()
                : services.findAllByOwnerIdOrderByIdAsc(caller.getId());
    }

    public List<RegisteredService> activeServices() {
        User caller = currentUser();
        return caller.getRole() == Role.ADMIN
                ? services.findAllByActiveTrue()
                : services.findAllByOwnerIdAndActiveTrue(caller.getId());
    }

    public String dashboardKey() {
        User caller = currentUser();
        return caller.getRole().name() + ":" + caller.getId();
    }
}
