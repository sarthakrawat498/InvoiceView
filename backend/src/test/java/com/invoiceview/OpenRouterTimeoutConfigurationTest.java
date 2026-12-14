package com.invoiceview;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.util.Properties;

import static org.assertj.core.api.Assertions.assertThat;

class OpenRouterTimeoutConfigurationTest {

    @Test
    void boundsTheSpringAiRequestTimeout() throws IOException {
        Properties properties = new Properties();
        try (var input = getClass().getResourceAsStream("/application.properties")) {
            assertThat(input).isNotNull();
            properties.load(input);
        }

        assertThat(properties.getProperty("spring.ai.openai.timeout")).isEqualTo("120s");
        assertThat(properties.getProperty("spring.ai.retry.max-attempts")).isEqualTo("2");
        assertThat(properties.getProperty("invoiceview.processing.max-concurrency")).isEqualTo("1");
        assertThat(properties.getProperty("spring.ai.openai.chat.options.model"))
                .contains("nvidia/nemotron-3.5-super-vl:free");
    }
}
