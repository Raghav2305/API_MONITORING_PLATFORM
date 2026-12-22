package com.raghav.monitor.report;

import com.raghav.monitor.common.ResourceNotFoundException;
import com.raghav.monitor.engine.HealthCheckResult;
import com.raghav.monitor.engine.HealthCheckResultRepository;
import com.raghav.monitor.engine.HealthCheckStatus;
import com.raghav.monitor.report.dto.ReportResponse;
import com.raghav.monitor.service.RegisteredService;
import com.raghav.monitor.service.ServiceAccess;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

@Service
@RequiredArgsConstructor
@Slf4j
public class ReportService {

    private static final DateTimeFormatter FILENAME_FMT = DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss");
    private static final DateTimeFormatter CSV_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final ServiceAccess access;
    private final HealthCheckResultRepository resultRepository;
    private final ReportRepository reportRepository;
    private final ReportStorageService storageService;

    @Transactional
    public ReportResponse generate(Long serviceId, LocalDateTime from, LocalDateTime to) {
        RegisteredService service = access.require(serviceId);

        List<HealthCheckResult> results = resultRepository
                .findAllByServiceIdAndCheckedAtBetweenOrderByCheckedAtDesc(serviceId, from, to);

        byte[] csv = buildCsv(service, results, from, to);

        String filename = "report_service" + serviceId + "_" + from.format(FILENAME_FMT) + ".csv";
        String location = storageService.store(filename, csv);
        String downloadUrl = storageService.getDownloadUrl(filename);

        Report report = new Report();
        report.setService(service);
        report.setFilename(filename);
        report.setStorageLocation(location);
        report.setPeriodFrom(from);
        report.setPeriodTo(to);
        report.setRowCount(results.size());
        reportRepository.save(report);

        log.info("Generated report {} — {} rows for service '{}'", filename, results.size(), service.getName());
        return ReportResponse.from(report, downloadUrl);
    }

    @Transactional(readOnly = true)
    public List<ReportResponse> listByService(Long serviceId) {
        access.require(serviceId);
        return reportRepository.findAllByServiceIdOrderByGeneratedAtDesc(serviceId)
                .stream()
                .map(r -> ReportResponse.from(r, storageService.getDownloadUrl(r.getFilename())))
                .toList();
    }

    @Transactional(readOnly = true)
    public Report requireDownload(String filename) {
        // Do not disclose the backing service ID or sign a URL for a foreign report.
        return reportRepository.findFirstByFilenameOrderByIdDesc(filename)
                .filter(report -> access.findVisible(report.getService().getId()).isPresent())
                .orElseThrow(() -> new ResourceNotFoundException("Report not found: " + filename));
    }

    private byte[] buildCsv(RegisteredService service, List<HealthCheckResult> results,
                             LocalDateTime from, LocalDateTime to) {
        long failures = results.stream().filter(r -> r.getStatus() != HealthCheckStatus.UP).count();
        double uptime = results.isEmpty() ? 100.0 : (results.size() - failures) * 100.0 / results.size();
        double avgResponse = results.stream().mapToLong(HealthCheckResult::getResponseTimeMs).average().orElse(0.0);

        StringBuilder sb = new StringBuilder();

        // summary header
        sb.append("# Service Report\n");
        sb.append("# Service: ").append(service.getName()).append("\n");
        sb.append("# URL: ").append(service.getBaseUrl()).append("\n");
        sb.append("# Period: ").append(from.format(CSV_FMT)).append(" to ").append(to.format(CSV_FMT)).append("\n");
        sb.append("# Total Checks: ").append(results.size()).append("\n");
        sb.append("# Uptime: ").append(String.format("%.2f%%", uptime)).append("\n");
        sb.append("# Avg Response Time: ").append(String.format("%.0f ms", avgResponse)).append("\n");
        sb.append("#\n");

        // data header
        sb.append("checked_at,status,response_time_ms,http_status\n");

        // rows
        for (HealthCheckResult r : results) {
            sb.append(r.getCheckedAt().format(CSV_FMT)).append(",")
              .append(r.getStatus()).append(",")
              .append(r.getResponseTimeMs()).append(",")
              .append(r.getHttpStatus() != null ? r.getHttpStatus() : "").append("\n");
        }

        return sb.toString().getBytes();
    }
}
