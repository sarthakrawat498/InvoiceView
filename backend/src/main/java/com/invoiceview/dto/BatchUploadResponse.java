package com.invoiceview.dto;

import java.util.List;
import java.util.UUID;

public record BatchUploadResponse(UUID batchId, List<InvoiceResponse> invoices) {
}
