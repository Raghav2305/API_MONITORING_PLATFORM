package com.raghav.monitor.engine;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDateTime;
import java.util.Optional;

public interface HealthCheckResultRepository extends JpaRepository<HealthCheckResult, Long> {

    Optional<HealthCheckResult> findTopByServiceIdOrderByCheckedAtDesc(Long serviceId);

    Page<HealthCheckResult> findAllByServiceIdOrderByCheckedAtDesc(Long serviceId, Pageable pageable);

    // used by cleanup job in Phase 4
    void deleteAllByCheckedAtBefore(LocalDateTime cutoff);
}
