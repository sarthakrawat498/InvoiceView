package com.invoiceview.service;

import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

@Component
public class ProcessingStageTimer {

    private static final Logger logger = LoggerFactory.getLogger(ProcessingStageTimer.class);

    private final MeterRegistry meterRegistry;

    public ProcessingStageTimer(MeterRegistry meterRegistry) {
        this.meterRegistry = meterRegistry;
    }

    public <T, E extends Exception> T record(String stage, TimedOperation<T, E> operation) throws E {
        Timer timer = Timer.builder("invoice.processing.stage.duration")
                .tag("stage", stage)
                .register(meterRegistry);
        Timer.Sample sample = Timer.start(meterRegistry);
        try {
            return operation.run();
        } finally {
            long elapsedNanos = sample.stop(timer);
            logger.debug("Invoice processing stage={} durationMs={}", stage, elapsedNanos / 1_000_000.0);
        }
    }

    @FunctionalInterface
    public interface TimedOperation<T, E extends Exception> {
        T run() throws E;
    }
}
