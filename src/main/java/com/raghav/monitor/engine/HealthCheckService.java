package com.raghav.monitor.engine;

import com.raghav.monitor.service.MonitoringConfig;
import com.raghav.monitor.service.RegisteredService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.reactive.function.client.WebClientRequestException;
import reactor.core.publisher.Mono;

import java.time.Duration;
import java.util.concurrent.TimeUnit;
import java.util.function.BooleanSupplier;

@Slf4j
@Service
@RequiredArgsConstructor
public class HealthCheckService {

    private final WebClient webClient;
    private final HealthCheckWriter writer;

    // Never hold a database connection while waiting for a remote endpoint.
    public void check(MonitoringConfig config, Mono<Void> stop, BooleanSupplier current) {
        RegisteredService service = config.getRegisteredService();
        long start = System.nanoTime();
        Integer httpCode = null;
        HealthCheckStatus status;
        long responseTimeMs;

        try {
            ResponseEntity<Void> response = webClient.get()
                    .uri(service.getBaseUrl())
                    .exchangeToMono(r -> Mono.just(ResponseEntity.status(r.statusCode()).<Void>build()))
                    .timeout(Duration.ofMillis(config.getTimeoutMs()))
                    .takeUntilOther(stop)
                    .block();
            if (response == null) return; // cancelled by a lifecycle change

            responseTimeMs = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - start);
            httpCode = response.getStatusCode().value();
            status = classify(httpCode, responseTimeMs, config);

        } catch (WebClientRequestException ex) {
            // connection refused, DNS failure, network error
            responseTimeMs = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - start);
            status = HealthCheckStatus.DOWN;
            log.warn("Health check failed for '{}': {}", service.getName(), ex.getMessage());
        } catch (Exception ex) { //NOSONAR — intentional: reactor wraps TimeoutException unpredictably; must catch broadly to mark service DOWN
            responseTimeMs = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - start);
            status = HealthCheckStatus.DOWN;
            log.warn("Health check timed out or errored for '{}': {}", service.getName(), ex.getMessage());
        }

        if (current.getAsBoolean()) {
            writer.record(config, buildResult(service, status, httpCode, responseTimeMs), current);
        }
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
