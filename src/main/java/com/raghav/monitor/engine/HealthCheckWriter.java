package com.raghav.monitor.engine;

import com.raghav.monitor.service.MonitoringConfig;
import com.raghav.monitor.service.MonitoringConfigRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Objects;
import java.util.function.BooleanSupplier;

@Service
@RequiredArgsConstructor
public class HealthCheckWriter {
    private final MonitoringConfigRepository configs;
    private final HealthCheckResultRepository results;
    private final ApplicationEventPublisher events;

    @Transactional
    public void record(MonitoringConfig polled, HealthCheckResult result, BooleanSupplier current) {
        Long id = result.getService().getId();
        MonitoringConfig live = configs.lockActiveForResult(id).orElse(null);
        if (live == null || !current.getAsBoolean()
                || !Objects.equals(live.getId(), polled.getId())
                || !live.getRegisteredService().getBaseUrl().equals(result.getService().getBaseUrl())
                || !live.getCronExpr().equals(polled.getCronExpr())
                || live.getTimeoutMs() != polled.getTimeoutMs()
                || live.getExpectedStatusCode() != polled.getExpectedStatusCode()) {
            return;
        }

        result.setService(live.getRegisteredService());
        results.save(result);
        events.publishEvent(new HealthCheckEvent(this, id, result.getStatus(), live.getAlertEmail()));
    }
}
