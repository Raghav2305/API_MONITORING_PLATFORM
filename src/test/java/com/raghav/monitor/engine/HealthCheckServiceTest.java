package com.raghav.monitor.engine;

import com.raghav.monitor.service.MonitoringConfig;
import com.raghav.monitor.service.MonitoringConfigRepository;
import com.raghav.monitor.service.RegisteredService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.web.reactive.function.client.ClientResponse;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Mono;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class HealthCheckServiceTest {

    @Mock WebClient webClient;
    @Mock HealthCheckResultRepository resultRepository;
    @Mock ApplicationEventPublisher eventPublisher;

    @Mock MonitoringConfigRepository configs;
    HealthCheckService healthCheckService;
    HealthCheckWriter writer;

    RegisteredService service;
    MonitoringConfig config;

    @BeforeEach
    void setUp() {
        writer = new HealthCheckWriter(configs, resultRepository, eventPublisher);
        healthCheckService = new HealthCheckService(webClient, writer);
        service = new RegisteredService();
        service.setId(1L);
        service.setName("test-service");
        service.setBaseUrl("http://example.com");

        config = new MonitoringConfig();
        config.setRegisteredService(service);
        config.setCronExpr("* * * * * *");
        config.setTimeoutMs(5000);
        config.setExpectedStatusCode(200);
        config.setAlertEmail("alert@test.com");
    }

    @Test
    void classify_returnsUp_whenStatusMatchesAndResponseFast() {
        assertThat(classify(200, 1000)).isEqualTo(HealthCheckStatus.UP);
    }

    @Test
    void classify_returnsDegraded_whenStatusMatchesButResponseSlow() {
        // 5000ms timeout × 80% = 4000ms threshold — 4500ms should be DEGRADED
        assertThat(classify(200, 4500)).isEqualTo(HealthCheckStatus.DEGRADED);
    }

    @Test
    void classify_returnsDown_whenStatusMismatch() {
        assertThat(classify(500, 100)).isEqualTo(HealthCheckStatus.DOWN);
    }

    @Test
    void classify_returnsDown_whenHttpCodeIsNull() {
        assertThat(classify(null, 100)).isEqualTo(HealthCheckStatus.DOWN);
    }

    @Test
    void check_publishesEvent_withCorrectServiceIdAndStatus() {
        when(webClient.get()).thenThrow(new RuntimeException("connection refused"));

        HealthCheckResult saved = new HealthCheckResult();
        saved.setStatus(HealthCheckStatus.DOWN);
        when(resultRepository.save(any())).thenReturn(saved);

        when(configs.lockActiveForResult(1L)).thenReturn(Optional.of(config));
        healthCheckService.check(config, Mono.never(), () -> true);

        ArgumentCaptor<HealthCheckEvent> captor = ArgumentCaptor.forClass(HealthCheckEvent.class);
        verify(eventPublisher).publishEvent(captor.capture());
        assertThat(captor.getValue().getStatus()).isEqualTo(HealthCheckStatus.DOWN);
        assertThat(captor.getValue().getServiceId()).isEqualTo(1L);
    }

    @Test
    void successfulCheckPublishesUp() {
        WebClient client = WebClient.builder().exchangeFunction(req ->
                Mono.just(ClientResponse.create(HttpStatus.OK).build())).build();
        when(configs.lockActiveForResult(1L)).thenReturn(Optional.of(config));
        new HealthCheckService(client, writer).check(config, Mono.never(), () -> true);
        verify(eventPublisher).publishEvent(argThat((HealthCheckEvent event) ->
                event.getStatus() == HealthCheckStatus.UP));
    }

    @Test
    void noResultOrAlertWhenServiceStoppedBeforeWrite() {
        when(webClient.get()).thenThrow(new RuntimeException("timeout"));
        when(configs.lockActiveForResult(1L)).thenReturn(Optional.empty());
        healthCheckService.check(config, Mono.never(), () -> true);
        verifyNoInteractions(resultRepository, eventPublisher);
    }

    @Test
    void supersededTaskCannotWriteAfterReactivation() {
        when(configs.lockActiveForResult(1L)).thenReturn(Optional.of(config));
        HealthCheckResult result = new HealthCheckResult();
        result.setService(service);
        writer.record(config, result, () -> false);
        verifyNoInteractions(resultRepository, eventPublisher);
    }

    private HealthCheckStatus classify(Integer httpCode, long responseTimeMs) {
        try {
            var method = HealthCheckService.class.getDeclaredMethod(
                    "classify", Integer.class, long.class, MonitoringConfig.class);
            method.setAccessible(true);
            return (HealthCheckStatus) method.invoke(healthCheckService, httpCode, responseTimeMs, config);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }
}
