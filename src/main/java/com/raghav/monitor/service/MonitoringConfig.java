package com.raghav.monitor.service;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "monitoring_configs")
@Getter
@Setter
@NoArgsConstructor
public class MonitoringConfig {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "service_id", nullable = false, unique = true)
    private RegisteredService registeredService;

    @Column(name = "cron_expr", nullable = false)
    private String cronExpr;

    @Column(name = "timeout_ms", nullable = false)
    private int timeoutMs = 5000;

    @Column(name = "expected_status_code", nullable = false)
    private int expectedStatusCode = 200;

    @Column(name = "alert_email")
    private String alertEmail;

    @Column(name = "min_uptime_pct", nullable = false)
    private double minUptimePct = 95.0;
}
