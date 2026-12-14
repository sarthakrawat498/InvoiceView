package com.invoiceview.config;

import java.net.URI;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.S3Configuration;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;

@Configuration
public class S3Config {

    @Bean
    StaticCredentialsProvider objectStorageCredentials(
            @Value("${invoiceview.storage.access-key}") String accessKey,
            @Value("${invoiceview.storage.secret-key}") String secretKey) {
        return StaticCredentialsProvider.create(AwsBasicCredentials.create(accessKey, secretKey));
    }

    @Bean
    S3Client objectStorageClient(
            @Value("${invoiceview.storage.endpoint}") URI endpoint,
            @Value("${invoiceview.storage.region}") String region,
            StaticCredentialsProvider objectStorageCredentials) {
        return S3Client.builder()
                .endpointOverride(endpoint)
                .region(Region.of(region))
                .credentialsProvider(objectStorageCredentials)
                .serviceConfiguration(storageConfiguration())
                .build();
    }

    @Bean
    S3Presigner objectStoragePresigner(
            @Value("${invoiceview.storage.endpoint}") URI endpoint,
            @Value("${invoiceview.storage.region}") String region,
            StaticCredentialsProvider objectStorageCredentials) {
        return S3Presigner.builder()
                .endpointOverride(endpoint)
                .region(Region.of(region))
                .credentialsProvider(objectStorageCredentials)
                .serviceConfiguration(storageConfiguration())
                .build();
    }

    private S3Configuration storageConfiguration() {
        return S3Configuration.builder()
                .pathStyleAccessEnabled(true)
                .checksumValidationEnabled(true)
                .build();
    }
}
