package com.invoiceview;

import com.invoiceview.service.BatchProcessingException;
import com.invoiceview.service.DocumentMediaService;
import com.invoiceview.service.InvoiceProcessingService;
import com.invoiceview.service.InvoiceStorageService;
import com.invoiceview.service.OpenRouterExtractionService;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;

import java.io.IOException;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class InvoiceProcessingServiceTest {
    @Test
    void deletesStoredObjectWhenExtractionFails() throws Exception {
        DocumentMediaService media = mock(DocumentMediaService.class);
        OpenRouterExtractionService extraction = mock(OpenRouterExtractionService.class);
        InvoiceStorageService storage = mock(InvoiceStorageService.class);
        InvoiceProcessingService service = new InvoiceProcessingService(media, extraction, storage, "configured");
        var file = new MockMultipartFile("files", "invoice.png", "image/png", new byte[]{1, 2, 3});
        var stored = new InvoiceStorageService.StoredInvoice("invoices", "key", file.getSize());

        when(media.detectContentType(file)).thenReturn("image/png");
        when(storage.reference(any(UUID.class), any(UUID.class), any())).thenReturn(stored);
        doThrow(new IOException("provider unavailable")).when(extraction).extract(file, "image/png");

        assertThatThrownBy(() -> service.prepare(UUID.randomUUID(), file))
                .isInstanceOf(BatchProcessingException.class)
                .hasMessage("AI extraction failed. Retry this file");
        verify(storage).store(file, stored, "image/png");
        verify(storage).delete(stored);
    }
}
