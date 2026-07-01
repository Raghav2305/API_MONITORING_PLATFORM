package com.raghav.monitor.alert;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface AlertLogRepository extends JpaRepository<AlertLog, Long> {

    List<AlertLog> findAllByServiceIdOrderByTriggeredAtDesc(Long serviceId);

    List<AlertLog> findAllByServiceIdAndResolvedOrderByTriggeredAtDesc(Long serviceId, boolean resolved);

    Optional<AlertLog> findTopByServiceIdAndAlertTypeAndResolvedFalse(Long serviceId, AlertType alertType);

    boolean existsByServiceIdAndAlertTypeAndResolvedFalse(Long serviceId, AlertType alertType);
}
