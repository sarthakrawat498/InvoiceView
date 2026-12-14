package com.invoiceview.service;

import com.invoiceview.dto.BatchUploadResponse;
import com.invoiceview.dto.InvoiceResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;

@Service
public class BatchUploadService {

    private static final Logger logger = LoggerFactory.getLogger(BatchUploadService.class);

    private final InvoiceProcessingService processingService;
    private final InvoiceTransactionService transactionService;
    private final Executor processingExecutor;
    private final int maxFilesPerBatch;

    public BatchUploadService(InvoiceProcessingService processingService,
                              InvoiceTransactionService transactionService,
                              @Qualifier("invoiceProcessingExecutor") Executor processingExecutor,
                              @Value("${invoiceview.upload.max-files-per-batch}") int maxFilesPerBatch) {
        this.processingService = processingService;
        this.transactionService = transactionService;
        this.processingExecutor = processingExecutor;
        this.maxFilesPerBatch = maxFilesPerBatch;
    }

    public BatchUploadResponse process(List<MultipartFile> files) {
        validateBatch(files);
        UUID batchId = UUID.randomUUID();
        List<CompletableFuture<PreparationOutcome>> futures = files.stream()
                .map(file -> CompletableFuture.supplyAsync(() -> prepare(batchId, file), processingExecutor))
                .toList();

        List<PreparationOutcome> outcomes = futures.stream().map(CompletableFuture::join).toList();
        List<InvoiceResponse> invoices = new ArrayList<>(files.size());
        for (int index = 0; index < outcomes.size(); index++) {
            PreparationOutcome outcome = outcomes.get(index);
            MultipartFile file = files.get(index);
            if (outcome.invoice() == null) {
                invoices.add(recordFailure(batchId, file, safeFailureMessage(outcome.failure())));
                continue;
            }
            try {
                invoices.add(transactionService.persist(batchId, outcome.invoice()));
            } catch (RuntimeException persistenceFailure) {
                cleanup(List.of(outcome.invoice()), persistenceFailure);
                invoices.add(recordFailure(batchId, file, "Invoice processing could not be completed"));
            }
        }
        return new BatchUploadResponse(batchId, invoices);
    }

    private PreparationOutcome prepare(UUID batchId, MultipartFile file) {
        try {
            return new PreparationOutcome(processingService.prepare(batchId, file), null);
        } catch (RuntimeException exception) {
            return new PreparationOutcome(null, exception);
        }
    }

    private void cleanup(List<PreparedInvoice> prepared, Throwable primaryFailure) {
        List<Exception> cleanupFailures = new ArrayList<>();
        for (PreparedInvoice invoice : prepared) {
            try {
                processingService.cleanup(invoice);
            } catch (Exception cleanupFailure) {
                cleanupFailures.add(cleanupFailure);
                primaryFailure.addSuppressed(cleanupFailure);
                logger.error("Could not delete compensated invoice object bucket={} key={}",
                        invoice.storedDocument().bucket(), invoice.storedDocument().key(), cleanupFailure);
            }
        }
        if (!cleanupFailures.isEmpty()) {
            logger.error("Batch compensation left {} object(s) requiring manual cleanup", cleanupFailures.size());
        }
    }

    private InvoiceResponse recordFailure(UUID batchId, MultipartFile file, String reason) {
        String filename = file.getOriginalFilename() == null ? "invoice" : file.getOriginalFilename();
        String suppliedType = file.getContentType();
        String contentType = suppliedType == null || suppliedType.isBlank()
                ? "application/octet-stream" : suppliedType.toLowerCase(java.util.Locale.ROOT);
        return transactionService.recordFailed(batchId, filename, contentType, reason);
    }

    private String safeFailureMessage(Throwable failure) {
        if (failure instanceof BatchProcessingException && failure.getMessage() != null) {
            return failure.getMessage();
        }
        return "Invoice processing could not be completed";
    }

    private void validateBatch(List<MultipartFile> files) {
        if (files == null || files.isEmpty()) {
            throw new IllegalArgumentException("At least one file is required");
        }
        if (files.size() > maxFilesPerBatch) {
            throw new IllegalArgumentException("A batch can contain at most " + maxFilesPerBatch + " files");
        }
    }

    private record PreparationOutcome(PreparedInvoice invoice, Throwable failure) {}
}
