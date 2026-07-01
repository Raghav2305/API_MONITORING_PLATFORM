package com.raghav.monitor.report;

import com.raghav.monitor.common.ApiResponse;
import com.raghav.monitor.common.ResourceNotFoundException;
import com.raghav.monitor.report.dto.ReportResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.time.LocalDateTime;
import java.util.List;

@RestController
@RequestMapping("/api/reports")
@RequiredArgsConstructor
@Tag(name = "Reports", description = "Generate and download CSV health reports per service")
public class ReportController {

    private final ReportService reportService;
    private final ReportRepository reportRepository;
    private final LocalFileReportStorageService localStorageService;

    @PostMapping("/{serviceId}/generate")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Generate a CSV report for a service over a date range (default: last 24h)")
    public ResponseEntity<ApiResponse<ReportResponse>> generate(
            @PathVariable Long serviceId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime to) {

        LocalDateTime effectiveTo = to != null ? to : LocalDateTime.now();
        LocalDateTime effectiveFrom = from != null ? from : effectiveTo.minusHours(24);

        ReportResponse response = reportService.generate(serviceId, effectiveFrom, effectiveTo);
        return ResponseEntity.ok(ApiResponse.ok(response));
    }

    @GetMapping("/{serviceId}")
    @PreAuthorize("hasAnyRole('ADMIN', 'VIEWER')")
    @Operation(summary = "List all generated reports for a service")
    public ResponseEntity<ApiResponse<List<ReportResponse>>> list(@PathVariable Long serviceId) {
        return ResponseEntity.ok(ApiResponse.ok(reportService.listByService(serviceId)));
    }

    @GetMapping("/download/{filename}")
    @PreAuthorize("hasAnyRole('ADMIN', 'VIEWER')")
    @Operation(summary = "Download a generated report file")
    public ResponseEntity<byte[]> download(@PathVariable String filename) {
        reportRepository.findByFilename(filename)
                .orElseThrow(() -> new ResourceNotFoundException("Report not found: " + filename));

        String location = localStorageService.getStoragePath(filename);
        try {
            byte[] content = Files.readAllBytes(Paths.get(location));
            return ResponseEntity.ok()
                    .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + filename + "\"")
                    .contentType(MediaType.parseMediaType("text/csv"))
                    .body(content);
        } catch (IOException ex) {
            throw new UncheckedIOException("Could not read report file: " + filename, ex);
        }
    }
}
