package com.invoiceview.dto;

import com.fasterxml.jackson.annotation.JsonPropertyDescription;

import java.math.BigDecimal;
import java.util.List;

public record ExtractedInvoice(
        @JsonPropertyDescription("Supplier or vendor legal/trading name exactly as printed") String vendorName,
        @JsonPropertyDescription("Supplier GSTIN; empty string when not present") String vendorGstin,
        @JsonPropertyDescription("Invoice number exactly as printed") String invoiceNumber,
        @JsonPropertyDescription("Invoice date exactly as printed; empty string when missing") String invoiceDate,
        @JsonPropertyDescription("Payment due date exactly as printed; empty string when missing") String dueDate,
        @JsonPropertyDescription("Purchase order number; empty string when missing") String purchaseOrderNumber,
        @JsonPropertyDescription("Currency code or symbol exactly as printed; empty string when missing") String currency,
        @JsonPropertyDescription("Printed subtotal before invoice-level discount and tax; -1 when not printed") BigDecimal subtotal,
        @JsonPropertyDescription("Printed total invoice-level discount; -1 when not printed. Do not include row-level discounts") BigDecimal discountTotal,
        @JsonPropertyDescription("Printed total of all taxes; -1 when not printed") BigDecimal taxTotal,
        @JsonPropertyDescription("Printed final invoice amount payable; -1 when not printed") BigDecimal grandTotal,
        @JsonPropertyDescription("Line items in printed order; copy printed values and never calculate missing numbers") List<ExtractedLineItem> lineItems
) {
    public record ExtractedLineItem(
            @JsonPropertyDescription("Description exactly as printed") String description,
            @JsonPropertyDescription("Printed quantity; -1 when missing") BigDecimal quantity,
            @JsonPropertyDescription("Printed unit price; -1 when missing") BigDecimal unitPrice,
            @JsonPropertyDescription("Printed row-level discount percentage; -1 when missing") BigDecimal discountRate,
            @JsonPropertyDescription("Printed row-level discount amount; -1 when missing. Never calculate it") BigDecimal discountAmount,
            @JsonPropertyDescription("Printed tax percentage; -1 when missing") BigDecimal taxRate,
            @JsonPropertyDescription("Printed tax amount for this row; -1 when missing") BigDecimal taxAmount,
            @JsonPropertyDescription("Printed pre-tax row total after row-level adjustments; -1 when missing") BigDecimal lineTotal,
            @JsonPropertyDescription("Printed HSN or SAC; empty string when missing") String hsnSac
    ) {}
}
