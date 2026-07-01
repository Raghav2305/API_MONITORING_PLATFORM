package com.raghav.monitor.engine;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface HealthCheckResultRepository extends JpaRepository<HealthCheckResult, Long> {

    Optional<HealthCheckResult> findTopByServiceIdOrderByCheckedAtDesc(Long serviceId);

    Page<HealthCheckResult> findAllByServiceIdOrderByCheckedAtDesc(Long serviceId, Pageable pageable);

    List<HealthCheckResult> findAllByServiceIdAndCheckedAtBetweenOrderByCheckedAtDesc(
            Long serviceId, LocalDateTime from, LocalDateTime to);

    @Query("SELECT COUNT(h) FROM HealthCheckResult h WHERE h.service.id = :serviceId AND h.checkedAt >= :since")
    long countByServiceIdSince(@Param("serviceId") Long serviceId, @Param("since") LocalDateTime since);

    @Query("SELECT COUNT(h) FROM HealthCheckResult h WHERE h.service.id = :serviceId AND h.checkedAt >= :since AND h.status != 'UP'")
    long countFailuresByServiceIdSince(@Param("serviceId") Long serviceId, @Param("since") LocalDateTime since);

    void deleteAllByCheckedAtBefore(LocalDateTime cutoff);
}
