package com.invoiceview.model;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Entity
@Table(name = "invoices")
public class Invoice {

    @Id
    @GeneratedValue
    private UUID id;

    @Column(name = "batch_id", nullable = false)
    private UUID batchId;

    @Column(name = "original_filename", nullable = false, length = 255)
    private String originalFilename;

    @Column(name = "content_type", nullable = false, length = 100)
    private String contentType;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private ProcessingStatus status;

    @Column(name = "vendor_name")
    private String vendorName;

    @Column(name = "vendor_name_normalized")
    private String vendorNameNormalized;

    @Column(name = "vendor_gstin", length = 15)
    private String vendorGstin;

    @Column(name = "invoice_number")
    private String invoiceNumber;

    @Column(name = "invoice_number_normalized")
    private String invoiceNumberNormalized;

    @Column(name = "invoice_date")
    private LocalDate invoiceDate;

    @Column(name = "due_date")
    private LocalDate dueDate;

    @Column(name = "purchase_order_number")
    private String purchaseOrderNumber;

    @Column(length = 3)
    private String currency;

    @Column(precision = 19, scale = 2)
    private BigDecimal subtotal;

    @Column(name = "discount_total", precision = 19, scale = 2)
    private BigDecimal discountTotal;

    @Column(name = "tax_total", precision = 19, scale = 2)
    private BigDecimal taxTotal;

    @Column(name = "grand_total", precision = 19, scale = 2)
    private BigDecimal grandTotal;

    @Column(name = "raw_extraction", columnDefinition = "jsonb")
    @JdbcTypeCode(SqlTypes.JSON)
    private String rawExtraction;

    @Column(name = "model_name")
    private String modelName;

    @Column(name = "failure_reason", length = 1000)
    private String failureReason;

    @Column(name = "storage_bucket", length = 100)
    private String storageBucket;

    @Column(name = "storage_object_key", length = 1000)
    private String storageObjectKey;

    @Column(name = "original_file_size")
    private Long originalFileSize;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Version
    private long version;

    @OneToMany(mappedBy = "invoice", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    @OrderBy("position ASC")
    private List<InvoiceLineItem> lineItems = new ArrayList<>();

    @OneToMany(mappedBy = "invoice", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    private List<ValidationIssue> validationIssues = new ArrayList<>();

    protected Invoice() {
    }

    public Invoice(UUID batchId, String originalFilename, String contentType) {
        this.batchId = batchId;
        this.originalFilename = originalFilename;
        this.contentType = contentType;
        this.status = ProcessingStatus.PROCESSING;
        this.createdAt = Instant.now();
        this.updatedAt = this.createdAt;
    }

    public void markFailed(String reason) {
        this.status = ProcessingStatus.FAILED;
        this.failureReason = reason;
        touch();
    }

    public void attachStoredDocument(String bucket, String objectKey, long fileSize) {
        this.storageBucket = bucket;
        this.storageObjectKey = objectKey;
        this.originalFileSize = fileSize;
        touch();
    }

    public void replaceLineItems(List<InvoiceLineItem> items) {
        lineItems.clear();
        items.forEach(this::addLineItem);
    }

    public void replaceIssues(List<ValidationIssue> issues) {
        validationIssues.clear();
        issues.forEach(this::addIssue);
    }

    private void addLineItem(InvoiceLineItem item) {
        item.attachTo(this);
        lineItems.add(item);
    }

    private void addIssue(ValidationIssue issue) {
        issue.attachTo(this);
        validationIssues.add(issue);
    }

    public void applyExtraction(String vendorName, String vendorNameNormalized, String vendorGstin,
                                String invoiceNumber, String invoiceNumberNormalized,
                                LocalDate invoiceDate, LocalDate dueDate, String purchaseOrderNumber,
                                String currency, BigDecimal subtotal, BigDecimal discountTotal,
                                BigDecimal taxTotal, BigDecimal grandTotal, String rawExtraction,
                                String modelName) {
        this.vendorName = vendorName;
        this.vendorNameNormalized = vendorNameNormalized;
        this.vendorGstin = vendorGstin;
        this.invoiceNumber = invoiceNumber;
        this.invoiceNumberNormalized = invoiceNumberNormalized;
        this.invoiceDate = invoiceDate;
        this.dueDate = dueDate;
        this.purchaseOrderNumber = purchaseOrderNumber;
        this.currency = currency;
        this.subtotal = subtotal;
        this.discountTotal = discountTotal;
        this.taxTotal = taxTotal;
        this.grandTotal = grandTotal;
        this.rawExtraction = rawExtraction;
        this.modelName = modelName;
        this.failureReason = null;
        touch();
    }

    public void applyCorrection(String vendorName, String vendorNameNormalized, String vendorGstin,
                                String invoiceNumber, String invoiceNumberNormalized,
                                LocalDate invoiceDate, LocalDate dueDate, String purchaseOrderNumber,
                                String currency, BigDecimal subtotal, BigDecimal discountTotal,
                                BigDecimal taxTotal, BigDecimal grandTotal) {
        this.vendorName = vendorName;
        this.vendorNameNormalized = vendorNameNormalized;
        this.vendorGstin = vendorGstin;
        this.invoiceNumber = invoiceNumber;
        this.invoiceNumberNormalized = invoiceNumberNormalized;
        this.invoiceDate = invoiceDate;
        this.dueDate = dueDate;
        this.purchaseOrderNumber = purchaseOrderNumber;
        this.currency = currency;
        this.subtotal = subtotal;
        this.discountTotal = discountTotal;
        this.taxTotal = taxTotal;
        this.grandTotal = grandTotal;
        touch();
    }

    public void setStatus(ProcessingStatus status) {
        this.status = status;
        touch();
    }

    private void touch() {
        this.updatedAt = Instant.now();
    }

    public UUID getId() { return id; }
    public UUID getBatchId() { return batchId; }
    public String getOriginalFilename() { return originalFilename; }
    public String getContentType() { return contentType; }
    public ProcessingStatus getStatus() { return status; }
    public String getVendorName() { return vendorName; }
    public String getVendorGstin() { return vendorGstin; }
    public String getInvoiceNumber() { return invoiceNumber; }
    public LocalDate getInvoiceDate() { return invoiceDate; }
    public LocalDate getDueDate() { return dueDate; }
    public String getPurchaseOrderNumber() { return purchaseOrderNumber; }
    public String getCurrency() { return currency; }
    public BigDecimal getSubtotal() { return subtotal; }
    public BigDecimal getDiscountTotal() { return discountTotal; }
    public BigDecimal getTaxTotal() { return taxTotal; }
    public BigDecimal getGrandTotal() { return grandTotal; }
    public String getModelName() { return modelName; }
    public String getFailureReason() { return failureReason; }
    public String getStorageBucket() { return storageBucket; }
    public String getStorageObjectKey() { return storageObjectKey; }
    public Long getOriginalFileSize() { return originalFileSize; }
    public boolean hasStoredDocument() { return storageBucket != null && storageObjectKey != null; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
    public List<InvoiceLineItem> getLineItems() { return lineItems; }
    public List<ValidationIssue> getValidationIssues() { return validationIssues; }
}
