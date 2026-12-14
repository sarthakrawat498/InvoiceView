package com.invoiceview.service;

import com.invoiceview.dto.ExtractedInvoice;
import com.invoiceview.model.InvoiceLineItem;
import com.invoiceview.model.IssueSeverity;
import com.invoiceview.model.ValidationIssue;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

@Service
public class InvoiceValidationService {

    private static final BigDecimal MONEY_TOLERANCE = new BigDecimal("0.02");
    private static final Pattern GSTIN = Pattern.compile("^[0-9]{2}[A-Z]{5}[0-9]{4}[A-Z][1-9A-Z]Z[0-9A-Z]$");

    public List<ValidationIssue> validate(ExtractedInvoice extracted, LocalDate invoiceDate,
                                          LocalDate dueDate, List<InvoiceLineItem> items) {
        List<ValidationIssue> issues = new ArrayList<>();

        require(extracted.vendorName(), "vendorName", "MISSING_VENDOR", "Vendor name was not found", issues);
        require(extracted.invoiceNumber(), "invoiceNumber", "MISSING_INVOICE_NUMBER", "Invoice number was not found", issues);
        require(extracted.invoiceDate(), "invoiceDate", "MISSING_INVOICE_DATE", "Invoice date was not found", issues);
        if (extracted.grandTotal() == null) {
            issues.add(error("grandTotal", "MISSING_GRAND_TOTAL", "Grand total was not found"));
        }
        if (extracted.vendorGstin() != null && !extracted.vendorGstin().isBlank()) {
            String gstin = extracted.vendorGstin().replaceAll("\\s", "").toUpperCase();
            if (!GSTIN.matcher(gstin).matches()) {
                issues.add(warning("vendorGstin", "INVALID_GSTIN",
                        "Vendor GSTIN does not match the expected Indian format"));
            } else if (!hasValidGstinChecksum(gstin)) {
                issues.add(warning("vendorGstin", "INVALID_GSTIN_CHECKSUM",
                        "Vendor GSTIN check character is invalid"));
            }
        }

        if (extracted.invoiceDate() != null && !extracted.invoiceDate().isBlank() && invoiceDate == null) {
            issues.add(error("invoiceDate", "INVALID_DATE", "Invoice date could not be interpreted"));
        }
        if (extracted.dueDate() != null && !extracted.dueDate().isBlank() && dueDate == null) {
            issues.add(error("dueDate", "INVALID_DATE", "Due date could not be interpreted"));
        }
        if (invoiceDate != null && dueDate != null && dueDate.isBefore(invoiceDate)) {
            issues.add(warning("dueDate", "DUE_BEFORE_INVOICE", "Due date is earlier than the invoice date"));
        }

        for (InvoiceLineItem item : items) {
            ExtractedInvoice.ExtractedLineItem source = extracted.lineItems() != null
                    && item.getPosition() <= extracted.lineItems().size()
                    ? extracted.lineItems().get(item.getPosition() - 1) : null;
            if (source != null && source.discountAmount() == null && item.getDiscountAmount() != null) {
                issues.add(info("lineItems[" + item.getPosition() + "].discountAmount", "DISCOUNT_AMOUNT_DERIVED",
                        "Line discount amount was calculated locally from printed values"));
            }
            if (source != null && source.lineTotal() == null && item.getLineTotal() != null) {
                issues.add(info("lineItems[" + item.getPosition() + "].lineTotal", "LINE_TOTAL_DERIVED",
                        "Line total was calculated locally from printed quantity, rate and discount"));
            }
            if (item.getQuantity() != null && item.getUnitPrice() != null && item.getLineTotal() != null) {
                BigDecimal expected = item.getQuantity().multiply(item.getUnitPrice())
                        .subtract(orZero(item.getDiscountAmount())).setScale(2, RoundingMode.HALF_UP);
                if (!closeEnough(expected, item.getLineTotal())) {
                    issues.add(info("lineItems[" + item.getPosition() + "]", "LINE_TOTAL_ADJUSTED",
                            "Printed line total differs from quantity × unit price and may include a row adjustment"));
                }
            }
            if (item.getDiscountRate() != null
                    && (item.getDiscountRate().signum() < 0 || item.getDiscountRate().compareTo(new BigDecimal("100")) > 0)) {
                issues.add(warning("lineItems[" + item.getPosition() + "].discountRate", "INVALID_DISCOUNT_RATE",
                        "Line discount rate must be between 0% and 100%"));
            }
        }

        if (extracted.subtotal() != null && !items.isEmpty()
                && items.stream().allMatch(item -> item.getLineTotal() != null)) {
            BigDecimal lineSum = items.stream()
                    .map(InvoiceLineItem::getLineTotal)
                    .filter(value -> value != null)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
            if (lineSum.signum() != 0 && !closeEnough(lineSum, extracted.subtotal())) {
                issues.add(warning("subtotal", "SUBTOTAL_MISMATCH", "Line-item totals do not reconcile with the subtotal"));
            }
        }


        if (extracted.taxTotal() != null && !items.isEmpty()
                && items.stream().allMatch(item -> item.getTaxAmount() != null)) {
            BigDecimal lineTaxSum = items.stream().map(InvoiceLineItem::getTaxAmount)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
            if (!closeEnough(lineTaxSum, extracted.taxTotal())) {
                issues.add(warning("taxTotal", "TAX_TOTAL_MISMATCH",
                        "Line-item tax amounts do not reconcile with the printed tax total"));
            }
        }

        if (extracted.subtotal() != null && extracted.grandTotal() != null) {
            BigDecimal calculated = extracted.subtotal()
                    .subtract(orZero(extracted.discountTotal()))
                    .add(orZero(extracted.taxTotal()));
            if (!closeEnough(calculated, extracted.grandTotal())) {
                issues.add(warning("grandTotal", "GRAND_TOTAL_MISMATCH",
                        "Subtotal − discounts + taxes does not reconcile with the grand total"));
            }
        }
        return issues;
    }

    private void require(String value, String field, String code, String message, List<ValidationIssue> issues) {
        if (value == null || value.isBlank()) issues.add(error(field, code, message));
    }

    private boolean closeEnough(BigDecimal left, BigDecimal right) {
        return left.subtract(right).abs().compareTo(MONEY_TOLERANCE) <= 0;
    }

    private BigDecimal orZero(BigDecimal value) { return value == null ? BigDecimal.ZERO : value; }
    private boolean hasValidGstinChecksum(String gstin) {
        int sum = 0;
        for (int index = 0; index < 14; index++) {
            int value = Character.digit(gstin.charAt(index), 36);
            int product = value * (index % 2 == 0 ? 1 : 2);
            sum += product / 36 + product % 36;
        }
        int checkValue = (36 - sum % 36) % 36;
        return Character.toUpperCase(Character.forDigit(checkValue, 36)) == gstin.charAt(14);
    }
    private ValidationIssue warning(String field, String code, String message) {
        return new ValidationIssue(IssueSeverity.WARNING, field, code, message);
    }
    private ValidationIssue info(String field, String code, String message) {
        return new ValidationIssue(IssueSeverity.INFO, field, code, message);
    }
    private ValidationIssue error(String field, String code, String message) {
        return new ValidationIssue(IssueSeverity.ERROR, field, code, message);
    }
}
