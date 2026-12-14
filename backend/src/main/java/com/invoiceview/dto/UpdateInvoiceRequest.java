package com.invoiceview.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public record UpdateInvoiceRequest(
        @NotBlank @Size(max = 255) String vendorName,
        @Size(max = 15) String vendorGstin,
        @NotBlank @Size(max = 255) String invoiceNumber,
        LocalDate invoiceDate,
        LocalDate dueDate,
        @Size(max = 255) String purchaseOrderNumber,
        @Size(min = 3, max = 3) String currency,
        @DecimalMin("0.00") BigDecimal subtotal,
        @DecimalMin("0.00") BigDecimal discountTotal,
        @DecimalMin("0.00") BigDecimal taxTotal,
        BigDecimal grandTotal,
        List<@Valid LineItemRequest> lineItems
) {
    public record LineItemRequest(
            @Size(max = 1000) String description,
            BigDecimal quantity,
            BigDecimal unitPrice,
            BigDecimal discountRate,
            BigDecimal discountAmount,
            BigDecimal taxRate,
            BigDecimal taxAmount,
            BigDecimal lineTotal,
            @Size(max = 20) String hsnSac
    ) {}
}
