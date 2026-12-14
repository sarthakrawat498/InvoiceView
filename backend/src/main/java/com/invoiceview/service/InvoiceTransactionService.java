package com.invoiceview.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.invoiceview.dto.ExtractedInvoice;
import com.invoiceview.dto.InvoiceResponse;
import com.invoiceview.model.Invoice;
import com.invoiceview.model.InvoiceLineItem;
import com.invoiceview.model.IssueSeverity;
import com.invoiceview.model.ProcessingStatus;
import com.invoiceview.model.ValidationIssue;
import com.invoiceview.repository.InvoiceRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeFormatterBuilder;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

@Service
public class InvoiceTransactionService {

    private static final List<DateTimeFormatter> DATE_FORMATS = List.of(
            DateTimeFormatter.ISO_LOCAL_DATE,
            strictFormatter("d/M/uuuu"), strictFormatter("d-M-uuuu"), strictFormatter("d.M.uuuu"),
            strictFormatter("d/M/uu"), strictFormatter("d-M-uu"),
            strictFormatter("d MMM uuuu"), strictFormatter("d MMMM uuuu")
    );

    private final InvoiceRepository invoiceRepository;
    private final InvoiceValidationService validationService;
    private final DuplicateDetectionService duplicateDetectionService;
    private final InvoiceNormalizer normalizer;
    private final ObjectMapper objectMapper;
    private final ProcessingStageTimer stageTimer;

    public InvoiceTransactionService(InvoiceRepository invoiceRepository,
                                     InvoiceValidationService validationService,
                                     DuplicateDetectionService duplicateDetectionService,
                                     InvoiceNormalizer normalizer,
                                     ObjectMapper objectMapper,
                                     ProcessingStageTimer stageTimer) {
        this.invoiceRepository = invoiceRepository;
        this.validationService = validationService;
        this.duplicateDetectionService = duplicateDetectionService;
        this.normalizer = normalizer;
        this.objectMapper = objectMapper;
        this.stageTimer = stageTimer;
    }

    @Transactional
    public InvoiceResponse persist(UUID batchId, PreparedInvoice prepared) {
        ExtractedInvoice raw = prepared.extraction();
        ExtractedInvoice extracted = sanitize(raw);
        String normalizedVendor = normalizer.vendorName(extracted.vendorName());
        String normalizedNumber = normalizer.invoiceNumber(extracted.invoiceNumber());
        String normalizedGstin = normalizer.gstin(extracted.vendorGstin());
        LocalDate invoiceDate = parseDate(extracted.invoiceDate());
        LocalDate dueDate = parseDate(extracted.dueDate());
        List<InvoiceLineItem> items = toLineItems(extracted);
        List<ValidationIssue> issues = new ArrayList<>(
                validationService.validate(extracted, invoiceDate, dueDate, items));

        Invoice invoice = new Invoice(batchId, safeFilename(prepared.filename()), prepared.contentType());
        var stored = prepared.storedDocument();
        invoice.attachStoredDocument(stored.bucket(), stored.key(), stored.size());
        invoice.applyExtraction(
                extracted.vendorName(), normalizedVendor, normalizedGstin,
                extracted.invoiceNumber(), normalizedNumber, invoiceDate, dueDate,
                extracted.purchaseOrderNumber(), normalizeCurrency(extracted.currency()),
                extracted.subtotal(), extracted.discountTotal(), extracted.taxTotal(), extracted.grandTotal(),
                toJson(raw), prepared.modelName());
        invoice.replaceLineItems(items);
        invoice.replaceIssues(issues);
        stageTimer.record("database", () -> invoiceRepository.saveAndFlush(invoice));

        var duplicate = duplicateDetectionService.findMatch(
                invoice, normalizedVendor, normalizedNumber, normalizedGstin);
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
        stageTimer.record("database", () -> invoiceRepository.saveAndFlush(invoice));
        return InvoiceResponse.from(invoice);
    }

    @Transactional
    public InvoiceResponse recordFailed(UUID batchId, String filename, String contentType, String reason) {
        Invoice invoice = new Invoice(batchId, safeFilename(filename), safeContentType(contentType));
        invoice.markFailed(reason);
        stageTimer.record("database", () -> invoiceRepository.saveAndFlush(invoice));
        return InvoiceResponse.from(invoice);
    }

    private List<InvoiceLineItem> toLineItems(ExtractedInvoice extracted) {
        if (extracted.lineItems() == null) return List.of();
        List<InvoiceLineItem> result = new ArrayList<>();
        for (int index = 0; index < extracted.lineItems().size(); index++) {
            var item = extracted.lineItems().get(index);
            result.add(new InvoiceLineItem(index + 1, item.description(), item.quantity(), item.unitPrice(),
                    item.discountRate(), item.discountAmount(), item.taxRate(), item.taxAmount(),
                    item.lineTotal(), item.hsnSac()));
        }
        return result;
    }

    private ExtractedInvoice sanitize(ExtractedInvoice value) {
        List<ExtractedInvoice.ExtractedLineItem> items = value.lineItems() == null ? List.of()
                : value.lineItems().stream()
                .map(item -> new ExtractedInvoice.ExtractedLineItem(
                        textOrNull(item.description()), missingToNull(item.quantity()), missingToNull(item.unitPrice()),
                        missingToNull(item.discountRate()), missingToNull(item.discountAmount()),
                        missingToNull(item.taxRate()), missingToNull(item.taxAmount()),
                        missingToNull(item.lineTotal()), textOrNull(item.hsnSac())))
                .toList();
        return new ExtractedInvoice(textOrNull(value.vendorName()), textOrNull(value.vendorGstin()),
                textOrNull(value.invoiceNumber()), textOrNull(value.invoiceDate()), textOrNull(value.dueDate()),
                textOrNull(value.purchaseOrderNumber()), textOrNull(value.currency()),
                missingToNull(value.subtotal()), missingToNull(value.discountTotal()),
                missingToNull(value.taxTotal()), missingToNull(value.grandTotal()), items);
    }

    private java.math.BigDecimal missingToNull(java.math.BigDecimal value) {
        return value != null && value.signum() < 0 ? null : value;
    }

    private String textOrNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    private LocalDate parseDate(String value) {
        if (value == null || value.isBlank()) return null;
        String candidate = value.trim().replace(',', ' ' ).replaceAll("\\s+", " ");
        for (DateTimeFormatter formatter : DATE_FORMATS) {
            try {
                return LocalDate.parse(candidate, formatter);
            } catch (DateTimeParseException ignored) {
                // Try the next known Indian invoice date representation.
            }
        }
        return null;
    }

    private String normalizeCurrency(String value) {
        if (value == null || value.isBlank()) return "INR";
        String normalized = value.trim().toUpperCase(Locale.ROOT).replace("₹", "INR");
        if (normalized.equals("RS") || normalized.equals("RS.") || normalized.equals("RUPEES")) return "INR";
        return normalized.matches("[A-Z]{3}") ? normalized : "INR";
    }

    private String safeFilename(String value) {
        String filename = value == null || value.isBlank() ? "invoice" : value;
        return filename.length() <= 255 ? filename : filename.substring(filename.length() - 255);
    }

    private String safeContentType(String value) {
        String contentType = value == null || value.isBlank() ? "application/octet-stream" : value;
        return contentType.length() <= 100 ? contentType : "application/octet-stream";
    }

    private String toJson(ExtractedInvoice value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("Could not serialize extraction", exception);
        }
    }

    private static DateTimeFormatter strictFormatter(String pattern) {
        return new DateTimeFormatterBuilder().parseCaseInsensitive().appendPattern(pattern)
                .toFormatter(Locale.ENGLISH).withResolverStyle(ResolverStyle.STRICT);
    }
}
