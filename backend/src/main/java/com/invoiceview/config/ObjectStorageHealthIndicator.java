package com.invoiceview.config;

import org.springframework.boot.health.contributor.Health;
import org.springframework.boot.health.contributor.HealthIndicator;
import org.springframework.stereotype.Component;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.invoiceview.service.InvoiceStorageService;

@Component("objectStorageHealthIndicator")
public class ObjectStorageHealthIndicator implements HealthIndicator {

    private static final Logger logger = LoggerFactory.getLogger(ObjectStorageHealthIndicator.class);

    private final InvoiceStorageService storageService;

    public ObjectStorageHealthIndicator(InvoiceStorageService storageService) {
        this.storageService = storageService;
    }

    @Override
    public Health health() {
        try {
            storageService.verifyBucketAccess();
            return Health.up().withDetail("bucket", "available").build();
        } catch (Exception exception) {
            logger.warn("Object storage health check failed with {}", exception.getClass().getSimpleName());
            return Health.down()
                    .withDetail("bucket", "unavailable")
                    .withDetail("errorType", exception.getClass().getSimpleName())
                    .build();
        }
    }
}
