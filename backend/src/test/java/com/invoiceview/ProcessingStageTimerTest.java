package com.invoiceview;

import com.invoiceview.service.ProcessingStageTimer;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.Test;

import java.io.IOException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ProcessingStageTimerTest {

    @Test
    void recordsStageDurationWhenTheOperationSucceeds() throws Exception {
        var registry = new SimpleMeterRegistry();
        var timer = new ProcessingStageTimer(registry);

        assertThat(timer.record("ai_extraction", () -> "result")).isEqualTo("result");
        assertThat(registry.get("invoice.processing.stage.duration")
                .tag("stage", "ai_extraction")
                .timer()
                .count()).isEqualTo(1);
    }

    @Test
    void recordsStageDurationAndPropagatesFailures() {
        var registry = new SimpleMeterRegistry();
        var timer = new ProcessingStageTimer(registry);

        assertThatThrownBy(() -> timer.<String, IOException>record("pdf_rendering", () -> {
            throw new IOException("render failed");
        })).isInstanceOf(IOException.class).hasMessage("render failed");
        assertThat(registry.get("invoice.processing.stage.duration")
                .tag("stage", "pdf_rendering")
                .timer()
                .count()).isEqualTo(1);
    }
}
