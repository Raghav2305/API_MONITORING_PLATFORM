package com.raghav.monitor.metrics;

import com.raghav.monitor.engine.HealthCheckResultRepository;
import com.raghav.monitor.metrics.dto.UptimeResponse;
import com.raghav.monitor.service.RegisteredServiceRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class MetricsServiceTest {

    @Mock HealthCheckResultRepository resultRepository;
    @Mock ServiceMetricsSummaryRepository summaryRepository;
    @Mock RegisteredServiceRepository serviceRepository;

    @InjectMocks MetricsService metricsService;

    @Test
    void getUptime_returns100_whenNoChecksExist() {
        when(serviceRepository.existsById(1L)).thenReturn(true);
        when(resultRepository.countByServiceIdSince(eq(1L), any(LocalDateTime.class))).thenReturn(0L);
        when(resultRepository.countFailuresByServiceIdSince(eq(1L), any(LocalDateTime.class))).thenReturn(0L);

        UptimeResponse response = metricsService.getUptime(1L, 30);

        assertThat(response.uptimePct()).isEqualTo(100.0);
        assertThat(response.totalChecks()).isZero();
    }

    @Test
    void getUptime_calculatesCorrectly_withMixedResults() {
        when(serviceRepository.existsById(1L)).thenReturn(true);
        when(resultRepository.countByServiceIdSince(eq(1L), any(LocalDateTime.class))).thenReturn(100L);
        when(resultRepository.countFailuresByServiceIdSince(eq(1L), any(LocalDateTime.class))).thenReturn(5L);

        UptimeResponse response = metricsService.getUptime(1L, 30);

        assertThat(response.uptimePct()).isEqualTo(95.0);
        assertThat(response.totalChecks()).isEqualTo(100L);
        assertThat(response.failureCount()).isEqualTo(5L);
    }

    @Test
    void getUptime_returns0_whenAllChecksFailed() {
        when(serviceRepository.existsById(1L)).thenReturn(true);
        when(resultRepository.countByServiceIdSince(eq(1L), any(LocalDateTime.class))).thenReturn(10L);
        when(resultRepository.countFailuresByServiceIdSince(eq(1L), any(LocalDateTime.class))).thenReturn(10L);

        UptimeResponse response = metricsService.getUptime(1L, 30);

        assertThat(response.uptimePct()).isEqualTo(0.0);
    }
}
