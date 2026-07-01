package com.raghav.monitor.report;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

@Service
@Profile("!prod")
@Slf4j
public class LocalFileReportStorageService implements ReportStorageService {

    @Value("${app.reports.storage-dir:./reports}")
    private String storageDir;

    @Value("${app.reports.base-url:http://localhost:8080}")
    private String baseUrl;

    @Override
    public String store(String filename, byte[] content) {
        try {
            Path dir = Paths.get(storageDir);
            Files.createDirectories(dir);
            Path file = dir.resolve(filename);
            Files.write(file, content);
            log.info("[STORAGE STUB] Saved report to {}", file.toAbsolutePath());
            return file.toAbsolutePath().toString();
        } catch (IOException ex) {
            throw new UncheckedIOException("Failed to write report file: " + filename, ex);
        }
    }

    @Override
    public String getDownloadUrl(String filename) {
        return baseUrl + "/api/reports/download/" + filename;
    }

    public String getStoragePath(String filename) {
        return Paths.get(storageDir).resolve(filename).toAbsolutePath().toString();
    }
}
