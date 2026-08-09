package com.raghav.monitor.engine;

import com.raghav.monitor.service.MonitoringConfig;
import com.raghav.monitor.service.MonitoringConfigRepository;
import jakarta.annotation.PreDestroy;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.TaskScheduler;
import org.springframework.scheduling.support.CronTrigger;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ScheduledFuture;

@Slf4j
@Component
@RequiredArgsConstructor
public class HealthCheckScheduler {

    private final TaskScheduler taskScheduler;
    private final MonitoringConfigRepository configRepository;
    private final HealthCheckService healthCheckService;

    // serviceId → running scheduled task
    private final Map<Long, ScheduledFuture<?>> scheduledTasks = new ConcurrentHashMap<>();

    // ApplicationReadyEvent fires after the full context + transactions are ready — safe for DB access
    @EventListener(ApplicationReadyEvent.class)
    public void scheduleAll() {
        List<MonitoringConfig> configs = configRepository.findAllWithActiveService();
        configs.forEach(c -> registerTask(c.getRegisteredService().getId(), c.getCronExpr()));
        log.info("Scheduled health checks for {} active service(s)", configs.size());
    }

    public void schedule(MonitoringConfig config) {
        Long serviceId = config.getRegisteredService().getId();
        registerTask(serviceId, config.getCronExpr());
        log.info("Scheduled health check for service '{}' [id={}] with cron '{}'",
                config.getRegisteredService().getName(), serviceId, config.getCronExpr());
    }

    public void cancel(Long serviceId) {
        cancelIfRunning(serviceId);
        log.info("Cancelled health check schedule for service id {}", serviceId);
    }

    @PreDestroy
    public void cancelAll() {
        scheduledTasks.values().forEach(f -> f.cancel(false));
        scheduledTasks.clear();
    }

    private void registerTask(Long serviceId, String cronExpr) {
        cancelIfRunning(serviceId);
        ScheduledFuture<?> future = taskScheduler.schedule(
                () -> runCheck(serviceId),
                new CronTrigger(cronExpr)
        );
        scheduledTasks.put(serviceId, future);
    }

    private void runCheck(Long serviceId) {
        // Reload config + service fresh from DB each run — no stale JPA objects held in memory
        configRepository.findByServiceIdWithService(serviceId).ifPresentOrElse(
                config -> {
                    if (!config.getRegisteredService().isActive()) {
                        // Deregistered after this run was already queued/in-flight — self-heal by
                        // dropping the stale task instead of polling a service the user removed.
                        log.warn("Service id {} is deregistered — cancelling stale schedule and skipping check", serviceId);
                        cancelIfRunning(serviceId);
                        return;
                    }
                    try {
                        healthCheckService.check(config.getRegisteredService(), config);
                    } catch (Exception ex) { //NOSONAR — circuit breaker: one failing service must not crash the scheduler thread
                        log.error("Unexpected error during health check for service id {}: {}",
                                serviceId, ex.getMessage());
                    }
                },
                () -> log.warn("No active config found for service id {} — skipping check", serviceId)
        );
    }

    private void cancelIfRunning(Long serviceId) {
        ScheduledFuture<?> existing = scheduledTasks.remove(serviceId);
        if (existing != null) existing.cancel(false);
    }
}
