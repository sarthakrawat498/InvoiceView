package com.invoiceview.service;

import java.io.IOException;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import software.amazon.awssdk.services.s3.model.HeadBucketRequest;
import software.amazon.awssdk.services.s3.model.DeleteObjectRequest;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;
import software.amazon.awssdk.services.s3.presigner.model.GetObjectPresignRequest;

@Service
public class InvoiceStorageService {

    private final S3Client s3Client;
    private final S3Presigner presigner;
    private final String bucket;
    private final Duration presignedUrlDuration;
    private final ProcessingStageTimer stageTimer;

    public InvoiceStorageService(S3Client s3Client, S3Presigner presigner,
                                 @Value("${invoiceview.storage.bucket}") String bucket,
                                 @Value("${invoiceview.storage.presigned-url-minutes}") long presignedUrlMinutes,
                                 ProcessingStageTimer stageTimer) {
        this.s3Client = s3Client;
        this.presigner = presigner;
        this.bucket = bucket;
        this.presignedUrlDuration = Duration.ofMinutes(presignedUrlMinutes);
        this.stageTimer = stageTimer;
    }

    public StoredInvoice reference(UUID batchId, UUID invoiceId, MultipartFile file) {
        String key = "originals/%s/%s".formatted(batchId, invoiceId);
        return new StoredInvoice(bucket, key, file.getSize());
    }

    public void store(MultipartFile file, StoredInvoice stored, String contentType) throws IOException {
        PutObjectRequest request = PutObjectRequest.builder()
                .bucket(stored.bucket())
                .key(stored.key())
                .contentType(contentType)
                .contentLength(stored.size())
                .metadata(java.util.Map.of("original-filename", safeMetadataFilename(file.getOriginalFilename())))
                .build();

        stageTimer.record("object_storage", () -> {
            try (var input = file.getInputStream()) {
                s3Client.putObject(request, RequestBody.fromInputStream(input, stored.size()));
            }
            return null;
        });
    }

    public void delete(StoredInvoice stored) {
        stageTimer.record("object_storage_cleanup", () -> {
            s3Client.deleteObject(DeleteObjectRequest.builder()
                    .bucket(stored.bucket())
                    .key(stored.key())
                    .build());
            return null;
        });
    }

    public PresignedDocument createDownloadUrl(String objectBucket, String objectKey) {
        GetObjectRequest getObject = GetObjectRequest.builder()
                .bucket(objectBucket)
                .key(objectKey)
                .build();
        GetObjectPresignRequest request = GetObjectPresignRequest.builder()
                .signatureDuration(presignedUrlDuration)
                .getObjectRequest(getObject)
                .build();
        var signed = presigner.presignGetObject(request);
        return new PresignedDocument(signed.url().toString(), Instant.now().plus(presignedUrlDuration));
    }

    public void verifyBucketAccess() {
        s3Client.headBucket(HeadBucketRequest.builder().bucket(bucket).build());
    }

    private String safeMetadataFilename(String originalFilename) {
        if (originalFilename == null || originalFilename.isBlank()) return "invoice";
        String ascii = originalFilename.replaceAll("[^\\x20-\\x7E]", "_");
        return ascii.length() > 255 ? ascii.substring(0, 255) : ascii;
    }

    public record StoredInvoice(String bucket, String key, long size) {}
    public record PresignedDocument(String url, Instant expiresAt) {}
}
