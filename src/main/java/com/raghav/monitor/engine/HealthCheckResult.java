package com.raghav.monitor.engine;

import com.raghav.monitor.service.RegisteredService;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

@Entity
@Table(name = "health_check_results")
@Getter
@Setter
@NoArgsConstructor
public class HealthCheckResult {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "service_id", nullable = false)
    private RegisteredService service;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private HealthCheckStatus status;

    @Column(name = "response_time_ms")
    private Long responseTimeMs;

    @Column(name = "http_status")
    private Integer httpStatus;

    @Column(name = "checked_at", nullable = false)
    private LocalDateTime checkedAt;

    @PrePersist
    private void prePersist() {
        checkedAt = LocalDateTime.now();
    }
}
