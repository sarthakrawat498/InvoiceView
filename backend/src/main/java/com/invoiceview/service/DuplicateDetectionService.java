package com.invoiceview.service;

import com.invoiceview.model.Invoice;
import com.invoiceview.repository.InvoiceRepository;
import org.springframework.stereotype.Service;

import java.util.Optional;

@Service
public class DuplicateDetectionService {

    private final InvoiceRepository invoiceRepository;

    public DuplicateDetectionService(InvoiceRepository invoiceRepository) {
        this.invoiceRepository = invoiceRepository;
    }

    public Optional<DuplicateMatch> findMatch(Invoice invoice, String normalizedVendorName,
                                              String normalizedInvoiceNumber, String normalizedGstin) {
        String identity = duplicateIdentity(normalizedVendorName, normalizedInvoiceNumber, normalizedGstin,
                invoice);
        if (identity != null) invoiceRepository.lockDuplicateIdentity(identity);
        if (normalizedInvoiceNumber != null) {
            Optional<Invoice> exact = normalizedGstin != null
                    ? invoiceRepository.findFirstByIdNotAndVendorGstinIgnoreCaseAndInvoiceNumberNormalized(
                            invoice.getId(), normalizedGstin, normalizedInvoiceNumber)
                    : normalizedVendorName == null ? Optional.empty()
                    : invoiceRepository.findFirstByIdNotAndVendorNameNormalizedAndInvoiceNumberNormalized(
                            invoice.getId(), normalizedVendorName, normalizedInvoiceNumber);
            if (exact.isPresent()) {
                return exact.map(match -> new DuplicateMatch(match.getId(), "SAME_VENDOR_AND_INVOICE_NUMBER"));
            }
        }

        if (normalizedInvoiceNumber == null && invoice.getGrandTotal() != null && invoice.getInvoiceDate() != null) {
            Optional<Invoice> fallback = normalizedGstin != null
                    ? invoiceRepository.findFirstByIdNotAndVendorGstinIgnoreCaseAndGrandTotalAndInvoiceDate(
                            invoice.getId(), normalizedGstin, invoice.getGrandTotal(), invoice.getInvoiceDate())
                    : normalizedVendorName == null ? Optional.empty()
                    : invoiceRepository.findFirstByIdNotAndVendorNameNormalizedAndGrandTotalAndInvoiceDate(
                            invoice.getId(), normalizedVendorName, invoice.getGrandTotal(), invoice.getInvoiceDate());
            return fallback.map(match -> new DuplicateMatch(match.getId(), "SAME_VENDOR_AMOUNT_AND_DATE"));
        }
        return Optional.empty();
    }

    private String duplicateIdentity(String vendorName, String invoiceNumber, String gstin, Invoice invoice) {
        String vendor = gstin != null ? "GSTIN:" + gstin
                : vendorName == null ? null : "NAME:" + vendorName;
        if (vendor == null) return null;
        if (invoiceNumber != null) return vendor + "|NUMBER:" + invoiceNumber;
        if (invoice.getGrandTotal() != null && invoice.getInvoiceDate() != null) {
            return vendor + "|AMOUNT:" + invoice.getGrandTotal().stripTrailingZeros().toPlainString()
                    + "|DATE:" + invoice.getInvoiceDate();
        }
        return null;
    }

    public record DuplicateMatch(java.util.UUID invoiceId, String reason) {}
}
