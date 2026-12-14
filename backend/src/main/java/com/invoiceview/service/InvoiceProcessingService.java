package com.invoiceview.service;

import java.util.UUID;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Service
public class InvoiceProcessingService {

    private static final Logger logger = LoggerFactory.getLogger(InvoiceProcessingService.class);

    private final DocumentMediaService documentMediaService;
    private final OpenRouterExtractionService extractionService;
    private final InvoiceStorageService storageService;
    private final String configuredModel;

    public InvoiceProcessingService(DocumentMediaService documentMediaService,
                                    OpenRouterExtractionService extractionService,
                                    InvoiceStorageService storageService,
                                    @Value("${spring.ai.openai.chat.options.model}") String configuredModel) {
        this.documentMediaService = documentMediaService;
        this.extractionService = extractionService;
        this.storageService = storageService;
        this.configuredModel = configuredModel;
    }

    public PreparedInvoice prepare(UUID batchId, MultipartFile file) {
        String filename = file.getOriginalFilename() == null ? "invoice" : file.getOriginalFilename();
        InvoiceStorageService.StoredInvoice stored = null;
        ProcessingStage stage = ProcessingStage.FILE_VALIDATION;
        try {
            if (file.isEmpty()) throw new IllegalArgumentException("File is empty");
            String contentType = documentMediaService.detectContentType(file);
            stage = ProcessingStage.OBJECT_STORAGE;
            stored = storageService.reference(batchId, UUID.randomUUID(), file);
            storageService.store(file, stored, contentType);

            stage = ProcessingStage.AI_EXTRACTION;
            var result = extractionService.extract(file, contentType);
            if (result.invoice() == null) {
                throw new IllegalStateException("The AI provider returned an empty result");
            }
            String actualModel = result.actualModel() == null ? configuredModel : result.actualModel();
            return new PreparedInvoice(filename, contentType, stored, result.invoice(), actualModel);
        } catch (Exception exception) {
            if (stored != null) {
                try {
                    storageService.delete(stored);
                } catch (Exception cleanupException) {
                    exception.addSuppressed(cleanupException);
                    logger.error("Could not clean up failed invoice upload bucket={} key={}",
                            stored.bucket(), stored.key(), cleanupException);
                }
            }
            throw new BatchProcessingException(safeFailureReason(stage, exception), exception);
        }
    }

    public void cleanup(PreparedInvoice invoice) {
        storageService.delete(invoice.storedDocument());
    }

    private String safeFailureReason(ProcessingStage stage, Exception exception) {
        if (stage == ProcessingStage.FILE_VALIDATION) {
            return exception instanceof IllegalArgumentException && exception.getMessage() != null
                    ? exception.getMessage() : "The file could not be read";
        }
        if (stage == ProcessingStage.OBJECT_STORAGE) {
            return "The original invoice could not be stored. Retry this file";
        }
        if (causeContains(exception, "timeout", "timed out")) {
            return "AI extraction timed out. Retry this file";
        }
        if (causeContains(exception, "structuredoutput", "schema validation", "empty json", "invalid json")) {
            return "The AI provider returned invalid structured data. Retry this file";
        }
        return "AI extraction failed. Retry this file";
    }

    private boolean causeContains(Throwable failure, String... needles) {
        for (Throwable current = failure; current != null; current = current.getCause()) {
            String haystack = (current.getClass().getName() + " " + current.getMessage())
                    .toLowerCase(java.util.Locale.ROOT);
            for (String needle : needles) {
                if (haystack.contains(needle)) return true;
            }
        }
        return false;
    }

    private enum ProcessingStage { FILE_VALIDATION, OBJECT_STORAGE, AI_EXTRACTION }
}
