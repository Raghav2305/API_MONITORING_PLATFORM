package com.raghav.monitor.metrics;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface ServiceMetricsSummaryRepository extends JpaRepository<ServiceMetricsSummary, Long> {

    List<ServiceMetricsSummary> findAllByServiceIdAndPeriodTypeOrderByPeriodStartDesc(
            Long serviceId, PeriodType periodType);

    Optional<ServiceMetricsSummary> findTopByServiceIdAndPeriodTypeOrderByPeriodStartDesc(
            Long serviceId, PeriodType periodType);

    boolean existsByServiceIdAndPeriodTypeAndPeriodStart(
            Long serviceId, PeriodType periodType, LocalDateTime periodStart);

    // latest summary per service for the dashboard
    @Query("""
            SELECT s FROM ServiceMetricsSummary s
            WHERE s.periodType = :periodType
            AND s.periodStart = (
                SELECT MAX(s2.periodStart) FROM ServiceMetricsSummary s2
                WHERE s2.service.id = s.service.id AND s2.periodType = :periodType
            )
            """)
    List<ServiceMetricsSummary> findLatestPerService(@Param("periodType") PeriodType periodType);
}
