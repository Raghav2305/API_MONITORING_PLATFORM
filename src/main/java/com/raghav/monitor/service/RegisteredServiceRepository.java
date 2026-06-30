package com.raghav.monitor.service;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface RegisteredServiceRepository extends JpaRepository<RegisteredService, Long> {

    List<RegisteredService> findAllByActiveTrue();

    boolean existsByNameAndActiveTrue(String name);
}
