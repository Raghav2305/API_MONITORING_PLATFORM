package com.raghav.monitor.service;

import com.raghav.monitor.common.ApiResponse;
import com.raghav.monitor.service.dto.RegisterServiceRequest;
import com.raghav.monitor.service.dto.ServiceResponse;
import com.raghav.monitor.service.dto.UpdateServiceRequest;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/services")
@RequiredArgsConstructor
@Tag(name = "Service Registry", description = "Register and manage monitored services")
public class ServiceController {

    private final RegisteredServiceService serviceService;

    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'VIEWER')")
    @Operation(summary = "List services visible to the current account")
    public ResponseEntity<ApiResponse<List<ServiceResponse>>> listAll() {
        return ResponseEntity.ok(ApiResponse.ok(serviceService.listAll()));
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'VIEWER')")
    @Operation(summary = "Get a service by ID")
    public ResponseEntity<ApiResponse<ServiceResponse>> getById(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.ok(serviceService.getById(id)));
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'VIEWER')")
    @Operation(summary = "Register a new service (optionally include monitoring config in the body)")
    public ResponseEntity<ApiResponse<ServiceResponse>> register(@Valid @RequestBody RegisterServiceRequest request) {
        ServiceResponse response = serviceService.register(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.ok(response, "Service registered successfully"));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'VIEWER')")
    @Operation(summary = "Update an existing service")
    public ResponseEntity<ApiResponse<ServiceResponse>> update(
            @PathVariable Long id,
            @Valid @RequestBody UpdateServiceRequest request) {
        return ResponseEntity.ok(ApiResponse.ok(serviceService.update(id, request)));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'VIEWER')")
    @Operation(summary = "Deregister a service (soft delete — sets active = false)")
    public ResponseEntity<ApiResponse<Void>> deregister(@PathVariable Long id) {
        serviceService.deregister(id);
        return ResponseEntity.ok(ApiResponse.ok(null, "Service deregistered successfully"));
    }
}
