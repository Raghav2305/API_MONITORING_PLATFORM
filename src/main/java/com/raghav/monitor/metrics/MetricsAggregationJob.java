package com.raghav.monitor.metrics;

import com.raghav.monitor.engine.HealthCheckResult;
import com.raghav.monitor.engine.HealthCheckResultRepository;
import com.raghav.monitor.engine.HealthCheckStatus;
import com.raghav.monitor.service.RegisteredService;
import com.raghav.monitor.service.RegisteredServiceRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Component
@RequiredArgsConstructor
@Slf4j
public class MetricsAggregationJob {

    private static final int RETENTION_DAYS = 30;

    private final RegisteredServiceRepository serviceRepository;
    private final HealthCheckResultRepository resultRepository;
    private final ServiceMetricsSummaryRepository summaryRepository;

    // Runs at midnight every day — aggregates the previous day's data per service
    @Scheduled(cron = "0 0 0 * * *")
    @Transactional
    public void aggregateDaily() {
        LocalDateTime dayStart = LocalDateTime.now().minusDays(1).toLocalDate().atStartOfDay();
        LocalDateTime dayEnd = dayStart.plusDays(1);

        log.info("Starting daily metrics aggregation for period {} → {}", dayStart, dayEnd);

        List<RegisteredService> services = serviceRepository.findAllByActiveTrue();
        for (RegisteredService service : services) {
            if (summaryRepository.existsByServiceIdAndPeriodTypeAndPeriodStart(
                    service.getId(), PeriodType.DAILY, dayStart)) {
                continue;
            }
            aggregate(service, PeriodType.DAILY, dayStart, dayEnd);
        }

        log.info("Daily aggregation complete for {} service(s)", services.size());
    }

    // Runs every hour — aggregates the previous hour's data
    @Scheduled(cron = "0 5 * * * *")
    @Transactional
    public void aggregateHourly() {
        LocalDateTime hourStart = LocalDateTime.now().minusHours(1)
                .withMinute(0).withSecond(0).withNano(0);
        LocalDateTime hourEnd = hourStart.plusHours(1);

        log.debug("Starting hourly metrics aggregation for period {} → {}", hourStart, hourEnd);

        List<RegisteredService> services = serviceRepository.findAllByActiveTrue();
        for (RegisteredService service : services) {
            if (summaryRepository.existsByServiceIdAndPeriodTypeAndPeriodStart(
                    service.getId(), PeriodType.HOURLY, hourStart)) {
                continue;
            }
            aggregate(service, PeriodType.HOURLY, hourStart, hourEnd);
        }
    }

    // Runs at 1am — delete health_check_results older than 30 days
    @Scheduled(cron = "0 0 1 * * *")
    @Transactional
    public void cleanupOldResults() {
        LocalDateTime cutoff = LocalDateTime.now().minusDays(RETENTION_DAYS);
        resultRepository.deleteAllByCheckedAtBefore(cutoff);
        log.info("Deleted health check results older than {} days (before {})", RETENTION_DAYS, cutoff);
    }

    private void aggregate(RegisteredService service, PeriodType periodType,
                           LocalDateTime from, LocalDateTime to) {
        List<HealthCheckResult> results =
                resultRepository.findAllByServiceIdAndCheckedAtBetweenOrderByCheckedAtDesc(
                        service.getId(), from, to);

        if (results.isEmpty()) {
            return;
        }

        int total = results.size();
        long failures = results.stream().filter(r -> r.getStatus() != HealthCheckStatus.UP).count();
        double avgResponseMs = results.stream()
                .mapToLong(HealthCheckResult::getResponseTimeMs)
                .average()
                .orElse(0.0);
        double uptimePct = (total - failures) * 100.0 / total;

        ServiceMetricsSummary summary = new ServiceMetricsSummary();
        summary.setService(service);
        summary.setPeriodType(periodType);
        summary.setPeriodStart(from);
        summary.setTotalChecks(total);
        summary.setFailureCount((int) failures);
        summary.setAvgResponseMs(avgResponseMs);
        summary.setUptimePct(uptimePct);

        summaryRepository.save(summary);
        log.debug("Aggregated {} [{}] {} checks — uptime {}%",
                service.getName(), periodType, total, String.format("%.1f", uptimePct));
    }
}
