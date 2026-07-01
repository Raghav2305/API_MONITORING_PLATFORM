package com.raghav.monitor.engine;

import com.raghav.monitor.service.MonitoringConfig;
import com.raghav.monitor.service.RegisteredService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.reactive.function.client.WebClientRequestException;
import reactor.core.publisher.Mono;

import java.time.Duration;
import java.time.Instant;

@Slf4j
@Service
@RequiredArgsConstructor
public class HealthCheckService {

    private final WebClient webClient;
    private final HealthCheckResultRepository resultRepository;
    private final ApplicationEventPublisher eventPublisher;

    @Transactional
    public HealthCheckResult check(RegisteredService service, MonitoringConfig config) {
        long start = Instant.now().toEpochMilli();
        Integer httpCode = null;
        HealthCheckStatus status;
        long responseTimeMs;

        try {
            ResponseEntity<Void> response = webClient.get()
                    .uri(service.getBaseUrl())
                    .exchangeToMono(r -> Mono.just(ResponseEntity.status(r.statusCode()).<Void>build()))
                    .timeout(Duration.ofMillis(config.getTimeoutMs()))
                    .block();

            responseTimeMs = Instant.now().toEpochMilli() - start;
            httpCode = response != null ? response.getStatusCode().value() : null;
            status = classify(httpCode, responseTimeMs, config);

        } catch (WebClientRequestException ex) {
            // connection refused, DNS failure, network error
            responseTimeMs = Instant.now().toEpochMilli() - start;
            status = HealthCheckStatus.DOWN;
            log.warn("Health check failed for '{}': {}", service.getName(), ex.getMessage());
        } catch (Exception ex) {
            // timeout (TimeoutException wrapped by reactor) and anything else
            responseTimeMs = Instant.now().toEpochMilli() - start;
            status = HealthCheckStatus.DOWN;
            log.warn("Health check timed out or errored for '{}': {}", service.getName(), ex.getMessage());
        }

        HealthCheckResult saved = resultRepository.save(buildResult(service, status, httpCode, responseTimeMs));

        if (status != HealthCheckStatus.UP) {
            eventPublisher.publishEvent(
                    new HealthCheckEvent(this, service.getId(), status, config.getAlertEmail()));
        }

        log.debug("Health check [{}] → {} ({}ms, HTTP {})", service.getName(), status, responseTimeMs, httpCode);
        return saved;
    }

    private HealthCheckStatus classify(Integer httpCode, long responseTimeMs, MonitoringConfig config) {
        if (httpCode == null || httpCode != config.getExpectedStatusCode()) {
            return HealthCheckStatus.DOWN;
        }
        // DEGRADED: correct status but response time exceeded 80% of the configured timeout
        return responseTimeMs > config.getTimeoutMs() * 0.8
                ? HealthCheckStatus.DEGRADED
                : HealthCheckStatus.UP;
    }

    private HealthCheckResult buildResult(RegisteredService service, HealthCheckStatus status,
                                          Integer httpCode, long responseTimeMs) {
        HealthCheckResult result = new HealthCheckResult();
        result.setService(service);
        result.setStatus(status);
        result.setHttpStatus(httpCode);
        result.setResponseTimeMs(responseTimeMs);
        return result;
    }
}
