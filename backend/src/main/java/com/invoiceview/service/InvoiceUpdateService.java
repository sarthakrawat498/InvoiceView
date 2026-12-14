package com.invoiceview.service;

import com.invoiceview.dto.ExtractedInvoice;
import com.invoiceview.dto.InvoiceResponse;
import com.invoiceview.dto.UpdateInvoiceRequest;
import com.invoiceview.model.Invoice;
import com.invoiceview.model.InvoiceLineItem;
import com.invoiceview.model.IssueSeverity;
import com.invoiceview.model.ProcessingStatus;
import com.invoiceview.model.ValidationIssue;
import com.invoiceview.repository.InvoiceRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.UUID;

@Service
public class InvoiceUpdateService {

    private final InvoiceRepository invoiceRepository;
    private final InvoiceNormalizer normalizer;
    private final InvoiceValidationService validationService;
    private final DuplicateDetectionService duplicateDetectionService;

    public InvoiceUpdateService(InvoiceRepository invoiceRepository, InvoiceNormalizer normalizer,
                                InvoiceValidationService validationService,
                                DuplicateDetectionService duplicateDetectionService) {
        this.invoiceRepository = invoiceRepository;
        this.normalizer = normalizer;
        this.validationService = validationService;
        this.duplicateDetectionService = duplicateDetectionService;
    }

    @Transactional
    public InvoiceResponse update(UUID id, UpdateInvoiceRequest request) {
        Invoice invoice = invoiceRepository.findById(id)
                .orElseThrow(() -> new NoSuchElementException("Invoice not found"));

        String normalizedVendor = normalizer.vendorName(request.vendorName());
        String normalizedNumber = normalizer.invoiceNumber(request.invoiceNumber());
        String normalizedGstin = normalizer.gstin(request.vendorGstin());
        List<InvoiceLineItem> items = toItems(request.lineItems());
        ExtractedInvoice validationInput = toValidationInput(request);
        List<ValidationIssue> issues = new ArrayList<>(validationService.validate(
                validationInput, request.invoiceDate(), request.dueDate(), items));

        invoice.applyCorrection(request.vendorName(), normalizedVendor, normalizedGstin,
                request.invoiceNumber(), normalizedNumber, request.invoiceDate(), request.dueDate(),
                request.purchaseOrderNumber(), request.currency() == null ? "INR" : request.currency().toUpperCase(),
                request.subtotal(), request.discountTotal(), request.taxTotal(), request.grandTotal());
        invoice.replaceLineItems(items);
        invoice.replaceIssues(issues);
        invoiceRepository.flush();

        var duplicate = duplicateDetectionService.findMatch(invoice, normalizedVendor, normalizedNumber, normalizedGstin);
        if (duplicate.isPresent()) {
            var match = duplicate.get();
            issues.add(new ValidationIssue(IssueSeverity.ERROR, "invoiceNumber", "POSSIBLE_DUPLICATE",
                    "Matches invoice " + match.invoiceId() + " by " + match.reason()));
            invoice.replaceIssues(issues);
            invoice.setStatus(ProcessingStatus.POSSIBLE_DUPLICATE);
        } else if (issues.stream().anyMatch(issue -> issue.getSeverity() != IssueSeverity.INFO)) {
            invoice.setStatus(ProcessingStatus.NEEDS_ATTENTION);
        } else {
            invoice.setStatus(ProcessingStatus.READY_FOR_REVIEW);
        }
        return InvoiceResponse.from(invoiceRepository.save(invoice));
    }

    private List<InvoiceLineItem> toItems(List<UpdateInvoiceRequest.LineItemRequest> requests) {
        if (requests == null) return List.of();
        List<InvoiceLineItem> result = new ArrayList<>();
        for (int index = 0; index < requests.size(); index++) {
            var item = requests.get(index);
            result.add(new InvoiceLineItem(index + 1, item.description(), item.quantity(), item.unitPrice(),
                    item.discountRate(), item.discountAmount(), item.taxRate(), item.taxAmount(),
                    item.lineTotal(), item.hsnSac()));
        }
        return result;
    }

    private ExtractedInvoice toValidationInput(UpdateInvoiceRequest request) {
        List<ExtractedInvoice.ExtractedLineItem> items = request.lineItems() == null ? List.of()
                : request.lineItems().stream()
                .map(item -> new ExtractedInvoice.ExtractedLineItem(item.description(), item.quantity(),
                        item.unitPrice(), item.discountRate(), item.discountAmount(), item.taxRate(),
                        item.taxAmount(), item.lineTotal(), item.hsnSac()))
                .toList();
        return new ExtractedInvoice(request.vendorName(), request.vendorGstin(), request.invoiceNumber(),
                request.invoiceDate() == null ? null : request.invoiceDate().toString(),
                request.dueDate() == null ? null : request.dueDate().toString(), request.purchaseOrderNumber(),
                request.currency(), request.subtotal(), request.discountTotal(), request.taxTotal(), request.grandTotal(),
                items);
    }
}
