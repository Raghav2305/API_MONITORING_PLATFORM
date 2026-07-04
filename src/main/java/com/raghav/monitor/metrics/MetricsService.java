package com.raghav.monitor.metrics;

import com.raghav.monitor.auth.Role;
import com.raghav.monitor.auth.User;
import com.raghav.monitor.auth.UserRepository;
import com.raghav.monitor.common.ResourceNotFoundException;
import com.raghav.monitor.engine.HealthCheckResult;
import com.raghav.monitor.engine.HealthCheckResultRepository;
import com.raghav.monitor.metrics.dto.DashboardEntryResponse;
import com.raghav.monitor.metrics.dto.MetricsSummaryResponse;
import com.raghav.monitor.metrics.dto.UptimeResponse;
import com.raghav.monitor.service.RegisteredService;
import com.raghav.monitor.service.RegisteredServiceRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class MetricsService {

    private final HealthCheckResultRepository resultRepository;
    private final ServiceMetricsSummaryRepository summaryRepository;
    private final RegisteredServiceRepository serviceRepository;
    private final UserRepository userRepository;

    public List<HealthCheckResult> getHistory(Long serviceId, LocalDateTime from, LocalDateTime to) {
        assertServiceExists(serviceId);
        return resultRepository.findAllByServiceIdAndCheckedAtBetweenOrderByCheckedAtDesc(serviceId, from, to);
    }

    public List<MetricsSummaryResponse> getSummaryHistory(Long serviceId, PeriodType periodType) {
        assertServiceExists(serviceId);
        return summaryRepository
                .findAllByServiceIdAndPeriodTypeOrderByPeriodStartDesc(serviceId, periodType)
                .stream()
                .map(MetricsSummaryResponse::from)
                .toList();
    }

    public UptimeResponse getUptime(Long serviceId, int days) {
        assertServiceExists(serviceId);
        LocalDateTime since = LocalDateTime.now().minusDays(days);
        long total = resultRepository.countByServiceIdSince(serviceId, since);
        long failures = resultRepository.countFailuresByServiceIdSince(serviceId, since);
        double uptime = total == 0 ? 100.0 : (total - failures) * 100.0 / total;
        return new UptimeResponse(serviceId, total, failures, uptime, days);
    }

    // Dashboard is built from active services + live raw data — works without any prior aggregation.
    // Avg response falls back to the latest daily summary if one exists.
    @Cacheable(value = "dashboard", key = "#root.target.currentUsername()")
    public List<DashboardEntryResponse> getDashboard() {
        LocalDateTime since24h = LocalDateTime.now().minusHours(24);
        User caller = currentUser();
        List<RegisteredService> services = caller.getRole() == Role.ADMIN
                ? serviceRepository.findAllByActiveTrue()
                : serviceRepository.findAllByOwnerIdAndActiveTrue(caller.getId());

        return services.stream().map(service -> {
            Long serviceId = service.getId();

            HealthCheckResult latestCheck = resultRepository
                    .findTopByServiceIdOrderByCheckedAtDesc(serviceId)
                    .orElse(null);

            long total = resultRepository.countByServiceIdSince(serviceId, since24h);
            long failures = resultRepository.countFailuresByServiceIdSince(serviceId, since24h);
            double uptimePct = total == 0 ? 100.0 : (total - failures) * 100.0 / total;

            Double avgResponseMs = summaryRepository
                    .findTopByServiceIdAndPeriodTypeOrderByPeriodStartDesc(serviceId, PeriodType.DAILY)
                    .map(ServiceMetricsSummary::getAvgResponseMs)
                    .orElse(null);

            return new DashboardEntryResponse(
                    serviceId,
                    service.getName(),
                    latestCheck != null ? latestCheck.getStatus() : null,
                    latestCheck != null ? latestCheck.getCheckedAt() : null,
                    avgResponseMs,
                    uptimePct
            );
        }).toList();
    }

    private void assertServiceExists(Long serviceId) {
        if (!serviceRepository.existsById(serviceId)) {
            throw new ResourceNotFoundException("Service", serviceId);
        }
    }

    private User currentUser() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        return userRepository.findByUsername(auth.getName())
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
    }

    public String currentUsername() {
        return SecurityContextHolder.getContext().getAuthentication().getName();
    }
}
