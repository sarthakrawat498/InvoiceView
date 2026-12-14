package com.invoiceview.service;

import java.util.NoSuchElementException;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.invoiceview.dto.DocumentAccessResponse;
import com.invoiceview.model.Invoice;
import com.invoiceview.repository.InvoiceRepository;

@Service
public class DocumentAccessService {

    private final InvoiceRepository invoiceRepository;
    private final InvoiceStorageService storageService;

    public DocumentAccessService(InvoiceRepository invoiceRepository, InvoiceStorageService storageService) {
        this.invoiceRepository = invoiceRepository;
        this.storageService = storageService;
    }

    @Transactional(readOnly = true)
    public DocumentAccessResponse access(UUID invoiceId) {
        Invoice invoice = invoiceRepository.findById(invoiceId)
                .orElseThrow(() -> new NoSuchElementException("Invoice not found"));
        if (!invoice.hasStoredDocument()) {
            throw new NoSuchElementException("The original document is not available");
        }
        var signed = storageService.createDownloadUrl(invoice.getStorageBucket(), invoice.getStorageObjectKey());
        return new DocumentAccessResponse(signed.url(), signed.expiresAt());
    }
}
