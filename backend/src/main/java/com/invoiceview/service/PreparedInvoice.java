package com.invoiceview.service;

import com.invoiceview.dto.ExtractedInvoice;

public record PreparedInvoice(
        String filename,
        String contentType,
        InvoiceStorageService.StoredInvoice storedDocument,
        ExtractedInvoice extraction,
        String modelName
) {
}
