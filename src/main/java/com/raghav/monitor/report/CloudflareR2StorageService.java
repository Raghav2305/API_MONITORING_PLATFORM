package com.raghav.monitor.report;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;
import software.amazon.awssdk.services.s3.presigner.model.GetObjectPresignRequest;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;

import java.net.URI;
import java.time.Duration;

@Service
@Profile("prod")
@Slf4j
public class CloudflareR2StorageService implements ReportStorageService {

    private final S3Client s3Client;
    private final S3Presigner presigner;
    private final String bucket;

    public CloudflareR2StorageService(
            @Value("${app.r2.endpoint}") String endpoint,
            @Value("${app.r2.access-key}") String accessKey,
            @Value("${app.r2.secret-key}") String secretKey,
            @Value("${app.r2.bucket}") String bucket) {

        this.bucket = bucket;

        var credentials = StaticCredentialsProvider.create(
                AwsBasicCredentials.create(accessKey, secretKey));

        this.s3Client = S3Client.builder()
                .endpointOverride(URI.create(endpoint))
                .credentialsProvider(credentials)
                .region(Region.of("auto"))
                .build();

        this.presigner = S3Presigner.builder()
                .endpointOverride(URI.create(endpoint))
                .credentialsProvider(credentials)
                .region(Region.of("auto"))
                .build();
    }

    @Override
    public String store(String filename, byte[] content) {
        s3Client.putObject(
                PutObjectRequest.builder()
                        .bucket(bucket)
                        .key(filename)
                        .contentType("text/csv")
                        .build(),
                RequestBody.fromBytes(content));
        log.info("Uploaded report {} to R2 bucket {}", filename, bucket);
        return filename;
    }

    @Override
    public String getDownloadUrl(String filename) {
        GetObjectPresignRequest presignRequest = GetObjectPresignRequest.builder()
                .signatureDuration(Duration.ofHours(1))
                .getObjectRequest(GetObjectRequest.builder()
                        .bucket(bucket)
                        .key(filename)
                        .build())
                .build();
        return presigner.presignGetObject(presignRequest).url().toString();
    }
}
