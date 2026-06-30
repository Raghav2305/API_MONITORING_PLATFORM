package com.raghav.monitor.service;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface MonitoringConfigRepository extends JpaRepository<MonitoringConfig, Long> {

    Optional<MonitoringConfig> findByRegisteredServiceId(Long serviceId);

    boolean existsByRegisteredServiceId(Long serviceId);
}
