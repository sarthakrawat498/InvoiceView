package com.invoiceview;

import com.invoiceview.model.InvoiceLineItem;
import com.invoiceview.dto.ExtractedInvoice;
import com.invoiceview.service.InvoiceValidationService;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class InvoiceValidationServiceTest {

    private final InvoiceValidationService service = new InvoiceValidationService();

    @Test
    void acceptsAReconciledInvoice() {
        var extracted = invoice("100.00", "18.00", "118.00");
        var items = List.of(new InvoiceLineItem(1, "Consulting", new BigDecimal("2"),
                new BigDecimal("50"), null, null, new BigDecimal("18"), new BigDecimal("18"),
                new BigDecimal("100"), "9983"));

        assertThat(service.validate(extracted, java.time.LocalDate.of(2026, 12, 1),
                java.time.LocalDate.of(2026, 12, 31), items)).isEmpty();
    }

    @Test
    void flagsGrandTotalAndLineArithmeticMismatches() {
        var extracted = invoice("100.00", "18.00", "125.00");
        var items = List.of(new InvoiceLineItem(1, "Consulting", new BigDecimal("2"),
                new BigDecimal("50"), null, null, new BigDecimal("18"), new BigDecimal("18"),
                new BigDecimal("90"), "9983"));

        assertThat(service.validate(extracted, java.time.LocalDate.of(2026, 12, 1),
                java.time.LocalDate.of(2026, 12, 31), items))
                .extracting(issue -> issue.getCode())
                .contains("LINE_TOTAL_ADJUSTED", "SUBTOTAL_MISMATCH", "GRAND_TOTAL_MISMATCH");
    }

    @Test
    void appliesInvoiceDiscountExactlyOnce() {
        var extracted = new ExtractedInvoice("Acme Supplies", "27AAPFU0939F1ZV", "INV-43",
                "01/12/2026", "31/12/2026", null, "₹",
                new BigDecimal("100.00"), new BigDecimal("10.00"), new BigDecimal("18.00"),
                new BigDecimal("108.00"), List.of());
        var items = List.of(new InvoiceLineItem(1, "Consulting", BigDecimal.ONE,
                new BigDecimal("100.00"), null, null, new BigDecimal("18"), new BigDecimal("18.00"),
                new BigDecimal("100.00"), "9983"));

        assertThat(service.validate(extracted, java.time.LocalDate.of(2026, 12, 1),
                java.time.LocalDate.of(2026, 12, 31), items)).isEmpty();
    }

    @Test
    void derivesPrintedLineDiscountLocallyAndReconcilesTheRow() {
        var extracted = invoice("90.00", "16.20", "106.20");
        var item = new InvoiceLineItem(1, "Discounted service", BigDecimal.ONE,
                new BigDecimal("100.00"), new BigDecimal("10"), null,
                new BigDecimal("18"), new BigDecimal("16.20"), new BigDecimal("90.00"), "9983");

        assertThat(item.getDiscountAmount()).isEqualByComparingTo("10.00");
        assertThat(service.validate(extracted, java.time.LocalDate.of(2026, 12, 1),
                java.time.LocalDate.of(2026, 12, 31), List.of(item)))
                .extracting(issue -> issue.getCode())
                .doesNotContain("LINE_TOTAL_ADJUSTED", "SUBTOTAL_MISMATCH", "GRAND_TOTAL_MISMATCH");
    }

    @Test
    void derivesDiscountAndLineTotalWhenOnlyRateIsExtracted() {
        var item = new InvoiceLineItem(1, "Discounted service", new BigDecimal("2"),
                new BigDecimal("18000.00"), new BigDecimal("10"), null,
                new BigDecimal("18"), new BigDecimal("5832.00"), null, "8517");

        assertThat(item.getDiscountAmount()).isEqualByComparingTo("3600.00");
        assertThat(item.getLineTotal()).isEqualByComparingTo("32400.00");
    }

    private ExtractedInvoice invoice(String subtotal, String tax, String grandTotal) {
        return new ExtractedInvoice("Acme Supplies", "27AAPFU0939F1ZV", "INV-42",
                "2026-12-01", "2026-12-31", null, "INR",
                new BigDecimal(subtotal), BigDecimal.ZERO, new BigDecimal(tax), new BigDecimal(grandTotal),
                List.of());
    }
}
