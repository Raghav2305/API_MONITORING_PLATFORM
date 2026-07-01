package com.raghav.monitor.report.dto;

import com.raghav.monitor.report.Report;

import java.time.LocalDateTime;

public record ReportResponse(
        Long id,
        Long serviceId,
        String filename,
        String downloadUrl,
        LocalDateTime periodFrom,
        LocalDateTime periodTo,
        int rowCount,
        LocalDateTime generatedAt
) {
    public static ReportResponse from(Report report, String downloadUrl) {
        return new ReportResponse(
                report.getId(),
                report.getService().getId(),
                report.getFilename(),
                downloadUrl,
                report.getPeriodFrom(),
                report.getPeriodTo(),
                report.getRowCount(),
                report.getGeneratedAt()
        );
    }
}
