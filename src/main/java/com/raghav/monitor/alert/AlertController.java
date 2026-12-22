package com.raghav.monitor.alert;

import com.raghav.monitor.alert.dto.AlertLogResponse;
import com.raghav.monitor.common.ApiResponse;
import com.raghav.monitor.common.ResourceNotFoundException;
import com.raghav.monitor.service.ServiceAccess;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.List;

@RestController
@RequestMapping("/api/alerts")
@RequiredArgsConstructor
@Tag(name = "Alerts", description = "Alert history and resolution")
public class AlertController {

    private final ServiceAccess access;
    private final AlertLogRepository alertLogRepository;

    @GetMapping("/{serviceId}")
    @PreAuthorize("hasAnyRole('ADMIN', 'VIEWER')")
    @Operation(summary = "All alerts for a service (optionally filter by resolved status)")
    public ResponseEntity<ApiResponse<List<AlertLogResponse>>> getAlerts(
            @PathVariable Long serviceId,
            @RequestParam(required = false) Boolean resolved) {

        access.require(serviceId);
        List<AlertLog> alerts = resolved != null
                ? alertLogRepository.findAllByServiceIdAndResolvedOrderByTriggeredAtDesc(serviceId, resolved)
                : alertLogRepository.findAllByServiceIdOrderByTriggeredAtDesc(serviceId);

        return ResponseEntity.ok(ApiResponse.ok(alerts.stream().map(AlertLogResponse::from).toList()));
    }

    @GetMapping("/{serviceId}/active")
    @PreAuthorize("hasAnyRole('ADMIN', 'VIEWER')")
    @Operation(summary = "Active (unresolved) alerts for a service")
    public ResponseEntity<ApiResponse<List<AlertLogResponse>>> getActiveAlerts(@PathVariable Long serviceId) {
        access.require(serviceId);
        List<AlertLogResponse> alerts = alertLogRepository
                .findAllByServiceIdAndResolvedOrderByTriggeredAtDesc(serviceId, false)
                .stream()
                .map(AlertLogResponse::from)
                .toList();
        return ResponseEntity.ok(ApiResponse.ok(alerts));
    }

    @PutMapping("/{alertId}/resolve")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Manually resolve an alert")
    public ResponseEntity<ApiResponse<AlertLogResponse>> resolve(@PathVariable Long alertId) {
        AlertLog alert = alertLogRepository.findById(alertId)
                .orElseThrow(() -> new ResourceNotFoundException("Alert", alertId));

        alert.setResolved(true);
        alert.setResolvedAt(LocalDateTime.now());
        alertLogRepository.save(alert);

        return ResponseEntity.ok(ApiResponse.ok(AlertLogResponse.from(alert)));
    }
}
