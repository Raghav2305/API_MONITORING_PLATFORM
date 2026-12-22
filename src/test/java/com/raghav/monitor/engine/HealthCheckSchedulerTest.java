package com.raghav.monitor.engine;

import com.raghav.monitor.service.MonitoringConfig;
import com.raghav.monitor.service.MonitoringConfigRepository;
import com.raghav.monitor.service.RegisteredService;
import org.junit.jupiter.api.Test;
import org.springframework.scheduling.TaskScheduler;
import org.springframework.scheduling.Trigger;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.ScheduledFuture;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

class HealthCheckSchedulerTest {
    private final TaskScheduler maintenance = mock(TaskScheduler.class);
    private final TaskScheduler polling = mock(TaskScheduler.class);
    private final MonitoringConfigRepository configs = mock(MonitoringConfigRepository.class);
    private final HealthCheckService checks = mock(HealthCheckService.class);
    private final HealthCheckScheduler scheduler = new HealthCheckScheduler(maintenance, polling, configs, checks);
    private final List<Runnable> refreshes = new ArrayList<>();
    private final List<Runnable> ticks = new ArrayList<>();
    private final List<ScheduledFuture<?>> futures = new ArrayList<>();
    private final MonitoringConfig active = config(1L, "* * * * * *");

    HealthCheckSchedulerTest() {
        when(maintenance.schedule(any(Runnable.class), any(Instant.class))).thenAnswer(call -> {
            refreshes.add(call.getArgument(0));
            return mock(ScheduledFuture.class);
        });
        when(polling.schedule(any(Runnable.class), any(Trigger.class))).thenAnswer(call -> {
            ticks.add(call.getArgument(0));
            ScheduledFuture<?> future = mock(ScheduledFuture.class);
            futures.add(future);
            return future;
        });
        when(configs.findAllWithActiveService()).thenReturn(List.of(active));
        when(configs.findByServiceIdWithService(1L)).thenReturn(Optional.of(active));
    }

    private static MonitoringConfig config(Long id, String cron) {
        RegisteredService service = new RegisteredService();
        service.setId(id);
        MonitoringConfig config = new MonitoringConfig();
        config.setRegisteredService(service);
        config.setCronExpr(cron);
        return config;
    }

    @Test
    void staleRefreshAndTickCannotReplaceOrPollAfterNewerChange() {
        scheduler.reconcile();
        scheduler.onChange(new ScheduleChanged(1L));
        scheduler.onChange(new ScheduleChanged(1L));
        refreshes.get(1).run();
        refreshes.get(0).run();
        ticks.get(0).run();
        verifyNoInteractions(checks);
        assertThat(ticks).hasSize(2);
        verify(futures.get(0)).cancel(false);
        verify(futures.get(1), never()).cancel(anyBoolean());
        ticks.get(1).run();
        verify(checks).check(eq(active), any(), any());
    }

    @Test
    void lostConfigCancelsTaskAndReconciliationRestoresItOnlyOnce() {
        scheduler.reconcile();
        when(configs.findByServiceIdWithService(1L)).thenReturn(Optional.empty());
        ticks.get(0).run();
        verify(futures.get(0)).cancel(false);
        verifyNoInteractions(checks);
        scheduler.reconcile();
        scheduler.reconcile();
        assertThat(ticks).hasSize(2);
        when(configs.findAllWithActiveService()).thenReturn(List.of());
        scheduler.reconcile();
        verify(futures.get(1)).cancel(false);
    }

    @Test
    void corruptCronDoesNotStopOtherSchedulesOrPreventLaterRepair() {
        MonitoringConfig bad = config(2L, "invalid");
        when(configs.findAllWithActiveService()).thenReturn(List.of(bad, active));
        scheduler.reconcile();
        assertThat(ticks).hasSize(1);
        ticks.get(0).run();
        verify(checks).check(eq(active), any(), any());
        bad.setCronExpr("@hourly");
        scheduler.reconcile();
        assertThat(ticks).hasSize(2);
    }

    @Test
    void failedReadDoesNotPermanentlyStopPolling() {
        scheduler.reconcile();
        when(configs.findByServiceIdWithService(1L)).thenThrow(new IllegalStateException("offline"))
                .thenReturn(Optional.of(active));
        ticks.get(0).run();
        ticks.get(0).run();
        verify(checks).check(eq(active), any(), any());
    }

    @Test
    void shutdownPreventsPendingRefreshFromRestartingPolling() {
        scheduler.onChange(new ScheduleChanged(1L));
        scheduler.cancelAll();
        refreshes.get(0).run();
        scheduler.reconcile();
        assertThat(ticks).isEmpty();
    }
}
