package com.invoiceview.dto;

import com.invoiceview.model.Invoice;
import com.invoiceview.model.InvoiceLineItem;
import com.invoiceview.model.ValidationIssue;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public record InvoiceResponse(
        UUID id,
        UUID batchId,
        String filename,
        String status,
        String vendorName,
        String vendorGstin,
        String invoiceNumber,
        LocalDate invoiceDate,
        LocalDate dueDate,
        String purchaseOrderNumber,
        String currency,
        BigDecimal subtotal,
        BigDecimal discountTotal,
        BigDecimal taxTotal,
        BigDecimal grandTotal,
        String modelName,
        boolean documentAvailable,
        Long originalFileSize,
        String failureReason,
        Instant createdAt,
        List<LineItemResponse> lineItems,
        List<IssueResponse> issues
) {
    public static InvoiceResponse from(Invoice invoice) {
        return new InvoiceResponse(
                invoice.getId(), invoice.getBatchId(), invoice.getOriginalFilename(), invoice.getStatus().name(),
                invoice.getVendorName(), invoice.getVendorGstin(), invoice.getInvoiceNumber(),
                invoice.getInvoiceDate(), invoice.getDueDate(), invoice.getPurchaseOrderNumber(),
                invoice.getCurrency(), invoice.getSubtotal(), invoice.getDiscountTotal(), invoice.getTaxTotal(),
                invoice.getGrandTotal(), invoice.getModelName(), invoice.hasStoredDocument(), invoice.getOriginalFileSize(),
                invoice.getFailureReason(), invoice.getCreatedAt(),
                invoice.getLineItems().stream().map(LineItemResponse::from).toList(),
                invoice.getValidationIssues().stream().map(IssueResponse::from).toList()
        );
    }

    public record LineItemResponse(
            int position, String description, BigDecimal quantity, BigDecimal unitPrice,
            BigDecimal discountRate, BigDecimal discountAmount, BigDecimal taxRate,
            BigDecimal taxAmount, BigDecimal lineTotal, String hsnSac
    ) {
        static LineItemResponse from(InvoiceLineItem item) {
            return new LineItemResponse(item.getPosition(), item.getDescription(), item.getQuantity(),
                    item.getUnitPrice(), item.getDiscountRate(), item.getDiscountAmount(), item.getTaxRate(),
                    item.getTaxAmount(), item.getLineTotal(), item.getHsnSac());
        }
    }

    public record IssueResponse(String severity, String field, String code, String message) {
        static IssueResponse from(ValidationIssue issue) {
            return new IssueResponse(issue.getSeverity().name(), issue.getFieldName(), issue.getCode(), issue.getMessage());
        }
    }
}
