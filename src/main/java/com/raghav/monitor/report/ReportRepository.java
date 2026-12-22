package com.raghav.monitor.report;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ReportRepository extends JpaRepository<Report, Long> {

    List<Report> findAllByServiceIdOrderByGeneratedAtDesc(Long serviceId);

    Optional<Report> findFirstByFilenameOrderByIdDesc(String filename);
}
