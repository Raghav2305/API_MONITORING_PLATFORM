package com.raghav.monitor.metrics;

import com.raghav.monitor.service.RegisteredService;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

@Entity
@Table(name = "service_metrics_summary")
@Getter
@Setter
@NoArgsConstructor
public class ServiceMetricsSummary {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "service_id", nullable = false)
    private RegisteredService service;

    @Enumerated(EnumType.STRING)
    @Column(name = "period_type", nullable = false)
    private PeriodType periodType;

    @Column(name = "avg_response_ms")
    private Double avgResponseMs;

    @Column(name = "uptime_pct")
    private Double uptimePct;

    @Column(name = "total_checks")
    private Integer totalChecks;

    @Column(name = "failure_count")
    private Integer failureCount;

    @Column(name = "period_start", nullable = false)
    private LocalDateTime periodStart;
}
