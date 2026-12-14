package com.invoiceview;

import com.invoiceview.dto.ExtractedInvoice;
import com.invoiceview.dto.InvoiceResponse;
import com.invoiceview.service.BatchProcessingException;
import com.invoiceview.service.BatchUploadService;
import com.invoiceview.service.InvoiceProcessingService;
import com.invoiceview.service.InvoiceStorageService;
import com.invoiceview.service.InvoiceTransactionService;
import com.invoiceview.service.PreparedInvoice;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class BatchUploadServiceTest {
    @Test
    void returnsSuccessfulAndFailedInvoicesIndependently() {
        InvoiceProcessingService processing = mock(InvoiceProcessingService.class);
        InvoiceTransactionService transactions = mock(InvoiceTransactionService.class);
        BatchUploadService service = new BatchUploadService(processing, transactions, Runnable::run, 5);
        var goodFile = new MockMultipartFile("files", "good.png", "image/png", new byte[]{1});
        var badFile = new MockMultipartFile("files", "bad.png", "image/png", new byte[]{2});
        var prepared = new PreparedInvoice("good.png", "image/png",
                new InvoiceStorageService.StoredInvoice("invoices", "key", 1),
                mock(ExtractedInvoice.class), "model");
        InvoiceResponse success = mock(InvoiceResponse.class);
        InvoiceResponse failed = mock(InvoiceResponse.class);

        when(processing.prepare(any(), org.mockito.ArgumentMatchers.eq(goodFile))).thenReturn(prepared);
        when(processing.prepare(any(), org.mockito.ArgumentMatchers.eq(badFile)))
                .thenThrow(new BatchProcessingException("Could not process invoice bad.png", new RuntimeException()));
        when(transactions.persist(any(), org.mockito.ArgumentMatchers.eq(prepared))).thenReturn(success);
        when(transactions.recordFailed(any(), org.mockito.ArgumentMatchers.eq("bad.png"),
                org.mockito.ArgumentMatchers.eq("image/png"), any())).thenReturn(failed);

        var response = service.process(List.of(goodFile, badFile));

        assertThat(response.invoices()).containsExactly(success, failed);
    }
}
