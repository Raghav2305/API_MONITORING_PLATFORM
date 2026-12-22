package com.raghav.monitor.engine;

import com.raghav.monitor.service.MonitoringConfig;
import com.raghav.monitor.service.MonitoringConfigRepository;
import jakarta.annotation.PreDestroy;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.TaskScheduler;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.scheduling.support.CronTrigger;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;
import reactor.core.publisher.Sinks;

import java.time.Instant;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ScheduledFuture;

@Slf4j
@Component
public class HealthCheckScheduler {

    private final TaskScheduler maintenance;
    private final TaskScheduler polling;
    private final MonitoringConfigRepository configs;
    private final HealthCheckService checks;
    private final Map<Long, Task> tasks = new ConcurrentHashMap<>();
    private final Set<Long> running = ConcurrentHashMap.newKeySet();
    private boolean closed;
    private volatile long changes;

    public HealthCheckScheduler(@Qualifier("taskScheduler") TaskScheduler maintenance,
                                @Qualifier("pollingScheduler") TaskScheduler polling,
                                MonitoringConfigRepository configs, HealthCheckService checks) {
        this.maintenance = maintenance;
        this.polling = polling;
        this.configs = configs;
        this.checks = checks;
    }

    // Invalidate synchronously on commit. Reload on a fresh thread outside the writer's
    // persistence context. The pending task also fences out older refresh callbacks.
    @TransactionalEventListener
    @CacheEvict(value = "dashboard", allEntries = true)
    public synchronized void onChange(ScheduleChanged change) {
        if (closed) return;
        changes++;
        Long id = change.serviceId();
        cancel(id);
        Task pending = new Task(id);
        tasks.put(id, pending);
        maintenance.schedule(() -> refresh(pending), Instant.now());
    }

    private void refresh(Task pending) {
        if (!pending.current()) return;
        MonitoringConfig config = configs.findByServiceIdWithService(pending.id).orElse(null);
        replace(pending, config);
    }

    private synchronized void replace(Task previous, MonitoringConfig config) {
        if (!previous.current()) return;
        cancel(previous.id);
        if (config != null && config.getRegisteredService().isActive()) install(config);
    }

    // Repair missed updates, failed refreshes and externally changed schedules.
    @EventListener(ApplicationReadyEvent.class)
    @Scheduled(initialDelay = 60000, fixedDelay = 60000)
    public void reconcile() {
        long snapshot = changes;
        var active = configs.findAllWithActiveService();
        synchronized (this) {
            // A concurrent commit can invalidate even a previously absent entry.
            // Its own refresh takes priority over this now-stale snapshot.
            if (closed || snapshot != changes) return;
            Set<Long> removed = new HashSet<>(tasks.keySet());
            for (MonitoringConfig config : active) {
                Long id = config.getRegisteredService().getId();
                removed.remove(id);
                Task current = tasks.get(id);
                if (current != null && current.matches(config)) continue;
                cancel(id);
                install(config);
            }
            removed.forEach(this::cancel);
        }
    }

    private void install(MonitoringConfig config) {
        Long id = config.getRegisteredService().getId();
        Task task = new Task(id);
        task.cron = config.getCronExpr();
        try {
            CronTrigger trigger = new CronTrigger(task.cron);
            tasks.put(id, task);
            task.future = polling.schedule(task, trigger);
            if (task.future == null) {
                tasks.remove(id);
                log.warn("No future execution for service {} with cron {}", id, task.cron);
                return;
            }
            log.info("Scheduled service {} with cron {}", id, task.cron);
        } catch (RuntimeException ex) {
            tasks.remove(id);
            log.error("Cannot schedule service {} with cron {}", id, task.cron, ex);
        }
    }

    private void cancel(Long id) {
        Task task = tasks.remove(id);
        if (task != null && task.future != null) {
            task.future.cancel(false);
            task.stop.tryEmitEmpty();
            log.info("Stopped polling service {}", id);
        }
    }

    @PreDestroy
    public synchronized void cancelAll() {
        closed = true;
        Set.copyOf(tasks.keySet()).forEach(this::cancel);
    }

    private final class Task implements Runnable {
        final Long id;
        final Sinks.Empty<Void> stop = Sinks.empty();
        String cron;
        ScheduledFuture<?> future;

        Task(Long id) {
            this.id = id;
        }

        boolean current() {
            return tasks.get(id) == this;
        }

        boolean matches(MonitoringConfig config) {
            return future != null && !future.isDone() && cron.equals(config.getCronExpr());
        }

        @Override
        public void run() {
            if (!current() || !running.add(id)) return;
            try {
                MonitoringConfig config = configs.findByServiceIdWithService(id).orElse(null);
                if (!current()) return;
                if (config == null || !config.getRegisteredService().isActive() || !cron.equals(config.getCronExpr())) {
                    replace(this, config);
                    return;
                }
                checks.check(config, stop.asMono(), this::current);
            } catch (RuntimeException ex) {
                log.error("Polling failed for service {}", id, ex);
            } finally {
                running.remove(id);
            }
        }
    }
}
