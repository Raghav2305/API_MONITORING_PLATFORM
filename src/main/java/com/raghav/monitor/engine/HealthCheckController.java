package com.raghav.monitor.engine;

import com.raghav.monitor.common.ApiResponse;
import com.raghav.monitor.common.ResourceNotFoundException;
import com.raghav.monitor.engine.dto.HealthCheckResultResponse;
import com.raghav.monitor.service.ServiceAccess;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/health")
@RequiredArgsConstructor
@Tag(name = "Health Checks", description = "View health check results per service")
public class HealthCheckController {

    private final ServiceAccess access;
    private final HealthCheckResultRepository resultRepository;

    @GetMapping("/{serviceId}/latest")
    @PreAuthorize("hasAnyRole('ADMIN', 'VIEWER')")
    @Operation(summary = "Get the latest health check result for a service")
    public ResponseEntity<ApiResponse<HealthCheckResultResponse>> latest(@PathVariable Long serviceId) {
        access.require(serviceId);
        HealthCheckResult result = resultRepository
                .findTopByServiceIdOrderByCheckedAtDesc(serviceId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "No health check results found for service id: " + serviceId));
        return ResponseEntity.ok(ApiResponse.ok(HealthCheckResultResponse.from(result)));
    }

    @GetMapping("/{serviceId}/history")
    @PreAuthorize("hasAnyRole('ADMIN', 'VIEWER')")
    @Operation(summary = "Get paginated health check history for a service")
    public ResponseEntity<ApiResponse<Page<HealthCheckResultResponse>>> history(
            @PathVariable Long serviceId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        access.require(serviceId);
        Page<HealthCheckResultResponse> results = resultRepository
                .findAllByServiceIdOrderByCheckedAtDesc(serviceId, PageRequest.of(page, size))
                .map(HealthCheckResultResponse::from);
        return ResponseEntity.ok(ApiResponse.ok(results));
    }
}
