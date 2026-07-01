package com.raghav.monitor.service;

import com.raghav.monitor.common.ApiResponse;
import com.raghav.monitor.service.dto.MonitoringConfigRequest;
import com.raghav.monitor.service.dto.MonitoringConfigResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/services/{serviceId}/config")
@RequiredArgsConstructor
@Tag(name = "Monitoring Config", description = "Manage per-service monitoring configuration")
public class MonitoringConfigController {

    private final MonitoringConfigService configService;

    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'VIEWER')")
    @Operation(summary = "Get the monitoring config for a service")
    public ResponseEntity<ApiResponse<MonitoringConfigResponse>> get(@PathVariable Long serviceId) {
        return ResponseEntity.ok(ApiResponse.ok(configService.getByServiceId(serviceId)));
    }

    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Create a monitoring config for a service")
    public ResponseEntity<ApiResponse<MonitoringConfigResponse>> create(
            @PathVariable Long serviceId,
            @Valid @RequestBody MonitoringConfigRequest request) {
        MonitoringConfigResponse response = configService.create(serviceId, request);
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.ok(response, "Monitoring config created"));
    }

    @PutMapping
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Update the monitoring config for a service")
    public ResponseEntity<ApiResponse<MonitoringConfigResponse>> update(
            @PathVariable Long serviceId,
            @Valid @RequestBody MonitoringConfigRequest request) {
        return ResponseEntity.ok(ApiResponse.ok(configService.update(serviceId, request)));
    }

    @DeleteMapping
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Delete the monitoring config for a service")
    public ResponseEntity<ApiResponse<Void>> delete(@PathVariable Long serviceId) {
        configService.delete(serviceId);
        return ResponseEntity.ok(ApiResponse.ok(null, "Monitoring config deleted"));
    }
}
