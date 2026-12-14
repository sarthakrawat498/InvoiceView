package com.invoiceview;

import com.invoiceview.service.InvoiceNormalizer;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class InvoiceNormalizerTest {

    private final InvoiceNormalizer normalizer = new InvoiceNormalizer();

    @Test
    void normalizesCommonIndianVendorSuffixes() {
        assertThat(normalizer.vendorName("Acme Supplies Pvt. Ltd."))
                .isEqualTo("ACMESUPPLIES");
    }

    @Test
    void normalizesInvoiceNumbersWithoutTreatingFormattingAsIdentity() {
        assertThat(normalizer.invoiceNumber("INV-2026 / 0042"))
                .isEqualTo("INV20260042");
    }

    @Test
    void preservesMeaningfulGstinCharacters() {
        assertThat(normalizer.gstin(" 27aacct1234a1z5 "))
                .isEqualTo("27AACCT1234A1Z5");
    }

    @Test
    void preservesIndianScriptVendorNames() {
        assertThat(normalizer.vendorName("भारत सप्लायर्स"))
                .isEqualTo("भारतसप्लायर्स");
    }
}
