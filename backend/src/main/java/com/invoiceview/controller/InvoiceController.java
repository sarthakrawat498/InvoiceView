package com.invoiceview.controller;

import com.invoiceview.dto.BatchUploadResponse;
import com.invoiceview.dto.DocumentAccessResponse;
import com.invoiceview.dto.InvoiceResponse;
import com.invoiceview.dto.UpdateInvoiceRequest;
import com.invoiceview.service.BatchUploadService;
import com.invoiceview.service.InvoiceQueryService;
import com.invoiceview.service.InvoiceUpdateService;
import com.invoiceview.service.DocumentAccessService;
import jakarta.validation.Valid;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/invoices")
public class InvoiceController {

    private final BatchUploadService batchUploadService;
    private final InvoiceQueryService queryService;
    private final InvoiceUpdateService updateService;
    private final DocumentAccessService documentAccessService;

    public InvoiceController(BatchUploadService batchUploadService, InvoiceQueryService queryService,
                             InvoiceUpdateService updateService, DocumentAccessService documentAccessService) {
        this.batchUploadService = batchUploadService;
        this.queryService = queryService;
        this.updateService = updateService;
        this.documentAccessService = documentAccessService;
    }

    @PostMapping(value = "/batches", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public BatchUploadResponse upload(@RequestPart("files") List<MultipartFile> files) {
        return batchUploadService.process(files);
    }

    @GetMapping("/{id}")
    public InvoiceResponse get(@PathVariable UUID id) {
        return queryService.get(id);
    }

    @GetMapping("/batches/{batchId}")
    public List<InvoiceResponse> getBatch(@PathVariable UUID batchId) {
        return queryService.getBatch(batchId);
    }

    @PutMapping("/{id}")
    public InvoiceResponse update(@PathVariable UUID id, @Valid @RequestBody UpdateInvoiceRequest request) {
        return updateService.update(id, request);
    }

    @GetMapping("/{id}/document-access")
    public DocumentAccessResponse documentAccess(@PathVariable UUID id) {
        return documentAccessService.access(id);
    }
}
