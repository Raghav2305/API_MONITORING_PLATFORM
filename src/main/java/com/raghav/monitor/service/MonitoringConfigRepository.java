package com.raghav.monitor.service;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface MonitoringConfigRepository extends JpaRepository<MonitoringConfig, Long> {

    Optional<MonitoringConfig> findByRegisteredServiceId(Long serviceId);

    boolean existsByRegisteredServiceId(Long serviceId);

    // Serialize the short result write with changes to either the service or its config.
    @Lock(LockModeType.PESSIMISTIC_READ)
    @Query("SELECT mc FROM MonitoringConfig mc JOIN FETCH mc.registeredService rs WHERE rs.id = :serviceId AND rs.active = true")
    Optional<MonitoringConfig> lockActiveForResult(@Param("serviceId") Long serviceId);

    // JOIN FETCH so registeredService is never lazy-loaded outside a session
    @Query("SELECT mc FROM MonitoringConfig mc JOIN FETCH mc.registeredService rs WHERE rs.active = true")
    List<MonitoringConfig> findAllWithActiveService();

    @Query("SELECT mc FROM MonitoringConfig mc JOIN FETCH mc.registeredService rs WHERE rs.id = :serviceId")
    Optional<MonitoringConfig> findByServiceIdWithService(@Param("serviceId") Long serviceId);
}
