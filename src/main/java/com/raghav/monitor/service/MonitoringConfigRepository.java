package com.raghav.monitor.service;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface MonitoringConfigRepository extends JpaRepository<MonitoringConfig, Long> {

    Optional<MonitoringConfig> findByRegisteredServiceId(Long serviceId);

    boolean existsByRegisteredServiceId(Long serviceId);

    // JOIN FETCH so registeredService is never lazy-loaded outside a session
    @Query("SELECT mc FROM MonitoringConfig mc JOIN FETCH mc.registeredService rs WHERE rs.active = true")
    List<MonitoringConfig> findAllWithActiveService();

    @Query("SELECT mc FROM MonitoringConfig mc JOIN FETCH mc.registeredService rs WHERE rs.id = :serviceId")
    Optional<MonitoringConfig> findByServiceIdWithService(@Param("serviceId") Long serviceId);
}
