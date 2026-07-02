package com.raghav.monitor.alert;

import com.raghav.monitor.engine.HealthCheckEvent;
import com.raghav.monitor.engine.HealthCheckResult;
import com.raghav.monitor.engine.HealthCheckResultRepository;
import com.raghav.monitor.engine.HealthCheckStatus;
import com.raghav.monitor.service.MonitoringConfig;
import com.raghav.monitor.service.MonitoringConfigRepository;
import com.raghav.monitor.service.RegisteredService;
import com.raghav.monitor.service.RegisteredServiceRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class AlertEvaluationServiceTest {

    @Mock AlertLogRepository alertLogRepository;
    @Mock HealthCheckResultRepository resultRepository;
    @Mock MonitoringConfigRepository configRepository;
    @Mock RegisteredServiceRepository serviceRepository;
    @Mock EmailService emailService;

    @InjectMocks AlertEvaluationService alertEvaluationService;

    static final Long SERVICE_ID = 1L;
    static final String ALERT_EMAIL = "alert@test.com";

    MonitoringConfig config;

    @BeforeEach
    void setUp() {
        RegisteredService service = new RegisteredService();
        service.setId(SERVICE_ID);

        config = new MonitoringConfig();
        config.setRegisteredService(service);
        config.setMinUptimePct(95.0);

        when(configRepository.findByRegisteredServiceId(SERVICE_ID)).thenReturn(Optional.of(config));
        when(serviceRepository.getReferenceById(SERVICE_ID)).thenReturn(service);

        // default: no history → no SLOW_RESPONSE trigger
        when(resultRepository.findAllByServiceIdOrderByCheckedAtDesc(eq(SERVICE_ID), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of()));

        // default: uptime fine
        when(resultRepository.countByServiceIdSince(eq(SERVICE_ID), any())).thenReturn(10L);
        when(resultRepository.countFailuresByServiceIdSince(eq(SERVICE_ID), any())).thenReturn(0L);
    }

    // ── DOWN rule ──────────────────────────────────────────────────────────────

    @Test
    void down_createsAlert_whenNoExistingUnresolvedDownAlert() {
        when(alertLogRepository.existsByServiceIdAndAlertTypeAndResolvedFalse(SERVICE_ID, AlertType.DOWN))
                .thenReturn(false);

        alertEvaluationService.onHealthCheck(downEvent());

        ArgumentCaptor<AlertLog> captor = ArgumentCaptor.forClass(AlertLog.class);
        verify(alertLogRepository).save(captor.capture());
        assertThat(captor.getValue().getAlertType()).isEqualTo(AlertType.DOWN);
        verify(emailService).sendAlert(eq(ALERT_EMAIL), anyString(), anyString());
    }

    @Test
    void down_doesNotCreateDuplicate_whenUnresolvedDownAlertExists() {
        when(alertLogRepository.existsByServiceIdAndAlertTypeAndResolvedFalse(SERVICE_ID, AlertType.DOWN))
                .thenReturn(true);

        alertEvaluationService.onHealthCheck(downEvent());

        verify(alertLogRepository, never()).save(any());
        verify(emailService, never()).sendAlert(any(), any(), any());
    }

    @Test
    void down_autoResolves_whenServiceRecoveredToUp() {
        AlertLog existingAlert = new AlertLog();
        existingAlert.setAlertType(AlertType.DOWN);
        when(alertLogRepository.findTopByServiceIdAndAlertTypeAndResolvedFalse(SERVICE_ID, AlertType.DOWN))
                .thenReturn(Optional.of(existingAlert));

        alertEvaluationService.onHealthCheck(upEvent());

        verify(alertLogRepository).save(existingAlert);
        assertThat(existingAlert.isResolved()).isTrue();
        assertThat(existingAlert.getResolvedAt()).isNotNull();
    }

    // ── SLOW_RESPONSE rule ────────────────────────────────────────────────────

    @Test
    void slowResponse_createsAlert_whenThreeConsecutiveDegraded() {
        when(resultRepository.findAllByServiceIdOrderByCheckedAtDesc(eq(SERVICE_ID), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(
                        resultWithStatus(HealthCheckStatus.DEGRADED),
                        resultWithStatus(HealthCheckStatus.DEGRADED),
                        resultWithStatus(HealthCheckStatus.DEGRADED)
                )));
        when(alertLogRepository.existsByServiceIdAndAlertTypeAndResolvedFalse(SERVICE_ID, AlertType.SLOW_RESPONSE))
                .thenReturn(false);

        alertEvaluationService.onHealthCheck(degradedEvent());

        ArgumentCaptor<AlertLog> captor = ArgumentCaptor.forClass(AlertLog.class);
        verify(alertLogRepository).save(captor.capture());
        assertThat(captor.getValue().getAlertType()).isEqualTo(AlertType.SLOW_RESPONSE);
    }

    @Test
    void slowResponse_doesNotTrigger_whenFewerThanThreeDegraded() {
        when(resultRepository.findAllByServiceIdOrderByCheckedAtDesc(eq(SERVICE_ID), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(
                        resultWithStatus(HealthCheckStatus.DEGRADED),
                        resultWithStatus(HealthCheckStatus.UP)
                )));

        alertEvaluationService.onHealthCheck(degradedEvent());

        verify(alertLogRepository, never()).save(any());
    }

    // ── LOW_UPTIME rule ───────────────────────────────────────────────────────

    @Test
    void lowUptime_createsAlert_whenUptimeBelowThreshold() {
        when(resultRepository.countByServiceIdSince(eq(SERVICE_ID), any())).thenReturn(100L);
        when(resultRepository.countFailuresByServiceIdSince(eq(SERVICE_ID), any())).thenReturn(10L); // 90% uptime < 95%
        when(alertLogRepository.existsByServiceIdAndAlertTypeAndResolvedFalse(SERVICE_ID, AlertType.LOW_UPTIME))
                .thenReturn(false);

        alertEvaluationService.onHealthCheck(upEvent());

        ArgumentCaptor<AlertLog> captor = ArgumentCaptor.forClass(AlertLog.class);
        verify(alertLogRepository).save(captor.capture());
        assertThat(captor.getValue().getAlertType()).isEqualTo(AlertType.LOW_UPTIME);
    }

    @Test
    void lowUptime_doesNotTrigger_whenUptimeAboveThreshold() {
        when(resultRepository.countByServiceIdSince(eq(SERVICE_ID), any())).thenReturn(100L);
        when(resultRepository.countFailuresByServiceIdSince(eq(SERVICE_ID), any())).thenReturn(2L); // 98% uptime

        alertEvaluationService.onHealthCheck(upEvent());

        verify(alertLogRepository, never()).save(any());
    }

    // ── Helpers ───────────────────────────────────────────────────────────────

    private HealthCheckEvent downEvent() {
        return new HealthCheckEvent(this, SERVICE_ID, HealthCheckStatus.DOWN, ALERT_EMAIL);
    }

    private HealthCheckEvent upEvent() {
        return new HealthCheckEvent(this, SERVICE_ID, HealthCheckStatus.UP, ALERT_EMAIL);
    }

    private HealthCheckEvent degradedEvent() {
        return new HealthCheckEvent(this, SERVICE_ID, HealthCheckStatus.DEGRADED, ALERT_EMAIL);
    }

    private HealthCheckResult resultWithStatus(HealthCheckStatus status) {
        HealthCheckResult r = new HealthCheckResult();
        r.setStatus(status);
        return r;
    }
}
