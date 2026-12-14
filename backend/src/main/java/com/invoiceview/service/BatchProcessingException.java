package com.invoiceview.service;

public class BatchProcessingException extends RuntimeException {
    public BatchProcessingException(String message, Throwable cause) {
        super(message, cause);
    }
}
