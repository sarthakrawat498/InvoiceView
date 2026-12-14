package com.invoiceview;

import com.invoiceview.repository.InvoiceRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@EnabledIfSystemProperty(named = "invoiceview.live-test", matches = "true")
class NeonDuplicateLockIntegrationTest {

    @Autowired
    private InvoiceRepository invoiceRepository;

    @Test
    @Transactional
    void acquiresThePostgresTransactionLockUsedForDuplicateSerialization() {
        assertThat(invoiceRepository.lockDuplicateIdentity("INVOICEVIEW-LIVE-LOCK-CHECK")).isNotNull();
    }
}
