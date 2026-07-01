package com.raghav.monitor.report;

public interface ReportStorageService {
    String store(String filename, byte[] content);
    String getDownloadUrl(String filename);
}
