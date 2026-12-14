package com.invoiceview.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.util.UUID;

@Entity
@Table(name = "validation_issues")
public class ValidationIssue {

    @Id
    @GeneratedValue
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "invoice_id", nullable = false)
    private Invoice invoice;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private IssueSeverity severity;

    @Column(name = "field_name", length = 100)
    private String fieldName;

    @Column(nullable = false, length = 100)
    private String code;

    @Column(nullable = false, length = 1000)
    private String message;

    protected ValidationIssue() {
    }

    public ValidationIssue(IssueSeverity severity, String fieldName, String code, String message) {
        this.severity = severity;
        this.fieldName = fieldName;
        this.code = code;
        this.message = message;
    }

    void attachTo(Invoice invoice) { this.invoice = invoice; }

    public IssueSeverity getSeverity() { return severity; }
    public String getFieldName() { return fieldName; }
    public String getCode() { return code; }
    public String getMessage() { return message; }
}
