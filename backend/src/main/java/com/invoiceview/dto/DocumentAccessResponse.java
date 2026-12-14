package com.invoiceview.dto;

import java.time.Instant;

public record DocumentAccessResponse(String url, Instant expiresAt) {
}
