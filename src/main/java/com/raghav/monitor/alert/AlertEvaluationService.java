package com.raghav.monitor.alert;

import com.raghav.monitor.engine.HealthCheckEvent;
import com.raghav.monitor.engine.HealthCheckResultRepository;
import com.raghav.monitor.engine.HealthCheckStatus;
import com.raghav.monitor.service.MonitoringConfig;
import com.raghav.monitor.service.MonitoringConfigRepository;
import com.raghav.monitor.service.RegisteredService;
import com.raghav.monitor.service.RegisteredServiceRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.event.TransactionalEventListener;

import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
@Slf4j
public class AlertEvaluationService {

    private static final int CONSECUTIVE_SLOW_THRESHOLD = 3;

    private final AlertLogRepository alertLogRepository;
    private final HealthCheckResultRepository resultRepository;
    private final MonitoringConfigRepository configRepository;
    private final RegisteredServiceRepository serviceRepository;
    private final EmailService emailService;

    @Async
    @TransactionalEventListener
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void onHealthCheck(HealthCheckEvent event) {
        Long serviceId = event.getServiceId();
        HealthCheckStatus status = event.getStatus();
        String alertEmail = event.getAlertEmail();

        evaluateDown(serviceId, status, alertEmail);
        evaluateSlowResponse(serviceId, status, alertEmail);
        evaluateUptime(serviceId, alertEmail);
    }

    private void evaluateDown(Long serviceId, HealthCheckStatus status, String alertEmail) {
        if (status == HealthCheckStatus.DOWN) {
            if (!alertLogRepository.existsByServiceIdAndAlertTypeAndResolvedFalse(serviceId, AlertType.DOWN)) {
                createAlert(serviceId, AlertType.DOWN, alertEmail,
                        "Service is DOWN", "Service id " + serviceId + " is currently DOWN.");
            }
        } else {
            // Auto-resolve if service recovered
            alertLogRepository.findTopByServiceIdAndAlertTypeAndResolvedFalse(serviceId, AlertType.DOWN)
                    .ifPresent(alert -> {
                        resolve(alert);
                        log.info("Auto-resolved DOWN alert for service id {} — service is back UP", serviceId);
                    });
        }
    }

    private void evaluateSlowResponse(Long serviceId, HealthCheckStatus status, String alertEmail) {
        List<HealthCheckStatus> lastThree = resultRepository
                .findAllByServiceIdOrderByCheckedAtDesc(serviceId, PageRequest.of(0, CONSECUTIVE_SLOW_THRESHOLD))
                .map(r -> r.getStatus())
                .toList();

        boolean allDegraded = lastThree.size() == CONSECUTIVE_SLOW_THRESHOLD
                && lastThree.stream().allMatch(s -> s == HealthCheckStatus.DEGRADED);

        if (allDegraded) {
            if (!alertLogRepository.existsByServiceIdAndAlertTypeAndResolvedFalse(serviceId, AlertType.SLOW_RESPONSE)) {
                createAlert(serviceId, AlertType.SLOW_RESPONSE, alertEmail,
                        "Slow response detected",
                        "Service id " + serviceId + " has been DEGRADED for " + CONSECUTIVE_SLOW_THRESHOLD + " consecutive checks.");
            }
        } else {
            alertLogRepository.findTopByServiceIdAndAlertTypeAndResolvedFalse(serviceId, AlertType.SLOW_RESPONSE)
                    .ifPresent(alert -> {
                        resolve(alert);
                        log.info("Auto-resolved SLOW_RESPONSE alert for service id {}", serviceId);
                    });
        }
    }

    private void evaluateUptime(Long serviceId, String alertEmail) {
        MonitoringConfig config = configRepository.findByRegisteredServiceId(serviceId).orElse(null);
        if (config == null) return;

        LocalDateTime since = LocalDateTime.now().minusHours(24);
        long total = resultRepository.countByServiceIdSince(serviceId, since);
        if (total == 0) return;

        long failures = resultRepository.countFailuresByServiceIdSince(serviceId, since);
        double uptimePct = (total - failures) * 100.0 / total;

        if (uptimePct < config.getMinUptimePct()) {
            if (!alertLogRepository.existsByServiceIdAndAlertTypeAndResolvedFalse(serviceId, AlertType.LOW_UPTIME)) {
                createAlert(serviceId, AlertType.LOW_UPTIME, alertEmail,
                        "Low uptime alert",
                        String.format("Service id %d uptime is %.1f%% — below threshold of %.1f%%",
                                serviceId, uptimePct, config.getMinUptimePct()));
            }
        } else {
            alertLogRepository.findTopByServiceIdAndAlertTypeAndResolvedFalse(serviceId, AlertType.LOW_UPTIME)
                    .ifPresent(alert -> {
                        resolve(alert);
                        log.info("Auto-resolved LOW_UPTIME alert for service id {} — uptime back to {:.1f}%",
                                serviceId, uptimePct);
                    });
        }
    }

    private void createAlert(Long serviceId, AlertType type, String alertEmail,
                             String subject, String body) {
        RegisteredService serviceRef = serviceRepository.getReferenceById(serviceId);

        AlertLog alert = new AlertLog();
        alert.setService(serviceRef);
        alert.setAlertType(type);
        alert.setNotifiedEmail(alertEmail);
        alertLogRepository.save(alert);

        log.warn("Alert created: [{}] for service id {}", type, serviceId);

        if (alertEmail != null && !alertEmail.isBlank()) {
            emailService.sendAlert(alertEmail, subject, body);
        }
    }

    private void resolve(AlertLog alert) {
        alert.setResolved(true);
        alert.setResolvedAt(LocalDateTime.now());
        alertLogRepository.save(alert);
    }
}
