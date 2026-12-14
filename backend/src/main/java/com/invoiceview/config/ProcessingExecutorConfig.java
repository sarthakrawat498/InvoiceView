package com.invoiceview.config;

import java.util.concurrent.Executor;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

@Configuration
public class ProcessingExecutorConfig {
    @Bean("invoiceProcessingExecutor")
    Executor invoiceProcessingExecutor(
            @Value("${invoiceview.processing.max-concurrency:1}") int maxConcurrency,
            @Value("${invoiceview.upload.max-files-per-batch}") int maxBatchSize) {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(maxConcurrency);
        executor.setMaxPoolSize(maxConcurrency);
        executor.setQueueCapacity(maxBatchSize);
        executor.setThreadNamePrefix("invoice-prepare-");
        executor.setWaitForTasksToCompleteOnShutdown(true);
        executor.setAwaitTerminationSeconds(30);
        executor.initialize();
        return executor;
    }
}
