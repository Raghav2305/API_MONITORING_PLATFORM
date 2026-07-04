package com.raghav.monitor.service;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface RegisteredServiceRepository extends JpaRepository<RegisteredService, Long> {

    List<RegisteredService> findAllByActiveTrue();

    List<RegisteredService> findAllByOwnerIdAndActiveTrue(Long ownerId);

    @Query("SELECT s FROM RegisteredService s LEFT JOIN FETCH s.owner ORDER BY s.id ASC")
    List<RegisteredService> findAllByOrderByIdAsc();

    @Query("SELECT s FROM RegisteredService s LEFT JOIN FETCH s.owner WHERE s.owner.id = :ownerId ORDER BY s.id ASC")
    List<RegisteredService> findAllByOwnerIdOrderByIdAsc(@Param("ownerId") Long ownerId);

    @Query("SELECT s FROM RegisteredService s LEFT JOIN FETCH s.owner WHERE s.id = :id AND s.owner.id = :ownerId")
    Optional<RegisteredService> findByIdAndOwnerId(@Param("id") Long id, @Param("ownerId") Long ownerId);

    boolean existsByNameAndActiveTrue(String name);

    boolean existsByNameAndActiveTrueAndOwnerId(String name, Long ownerId);
}
