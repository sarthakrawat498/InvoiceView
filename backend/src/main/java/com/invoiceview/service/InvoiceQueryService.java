package com.invoiceview.service;

import com.invoiceview.dto.InvoiceResponse;
import com.invoiceview.repository.InvoiceRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.NoSuchElementException;
import java.util.UUID;

@Service
public class InvoiceQueryService {

    private final InvoiceRepository invoiceRepository;

    public InvoiceQueryService(InvoiceRepository invoiceRepository) {
        this.invoiceRepository = invoiceRepository;
    }

    @Transactional(readOnly = true)
    public InvoiceResponse get(UUID id) {
        return invoiceRepository.findById(id)
                .map(InvoiceResponse::from)
                .orElseThrow(() -> new NoSuchElementException("Invoice not found"));
    }

    @Transactional(readOnly = true)
    public List<InvoiceResponse> getBatch(UUID batchId) {
        return invoiceRepository.findAllByBatchIdOrderByCreatedAtAsc(batchId).stream()
                .map(InvoiceResponse::from)
                .toList();
    }
}
