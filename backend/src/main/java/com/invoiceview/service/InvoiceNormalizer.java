package com.invoiceview.service;

import org.springframework.stereotype.Component;

import java.util.Locale;
import java.text.Normalizer;

@Component
public class InvoiceNormalizer {

    public String vendorName(String value) {
        if (value == null || value.isBlank()) return null;
        String normalized = Normalizer.normalize(value, Normalizer.Form.NFKC)
                .toUpperCase(Locale.ROOT)
                .replaceAll("[^\\p{L}\\p{M}\\p{N}]", "")
                .replaceAll("(PRIVATE|PVT|LIMITED|LTD)+$", "");
        return normalized.isBlank() ? null : normalized;
    }

    public String invoiceNumber(String value) {
        if (value == null || value.isBlank()) return null;
        String normalized = Normalizer.normalize(value, Normalizer.Form.NFKC)
                .toUpperCase(Locale.ROOT).replaceAll("[^\\p{L}\\p{M}\\p{N}]", "");
        return normalized.isBlank() ? null : normalized;
    }

    public String gstin(String value) {
        if (value == null || value.isBlank()) return null;
        String normalized = value.toUpperCase(Locale.ROOT).replaceAll("[^A-Z0-9]", "");
        return normalized.isBlank() ? null : normalized;
    }
}
