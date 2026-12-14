package com.invoiceview.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.UUID;

@Entity
@Table(name = "invoice_line_items")
public class InvoiceLineItem {

    @Id
    @GeneratedValue
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "invoice_id", nullable = false)
    private Invoice invoice;

    @Column(nullable = false)
    private int position;

    @Column(length = 1000)
    private String description;

    @Column(precision = 19, scale = 4)
    private BigDecimal quantity;

    @Column(name = "unit_price", precision = 19, scale = 4)
    private BigDecimal unitPrice;

    @Column(name = "discount_rate", precision = 7, scale = 4)
    private BigDecimal discountRate;

    @Column(name = "discount_amount", precision = 19, scale = 2)
    private BigDecimal discountAmount;

    @Column(name = "tax_rate", precision = 7, scale = 4)
    private BigDecimal taxRate;

    @Column(name = "tax_amount", precision = 19, scale = 2)
    private BigDecimal taxAmount;

    @Column(name = "line_total", precision = 19, scale = 2)
    private BigDecimal lineTotal;

    @Column(name = "hsn_sac", length = 20)
    private String hsnSac;

    protected InvoiceLineItem() {
    }

    public InvoiceLineItem(int position, String description, BigDecimal quantity, BigDecimal unitPrice,
                           BigDecimal discountRate, BigDecimal discountAmount, BigDecimal taxRate,
                           BigDecimal taxAmount, BigDecimal lineTotal, String hsnSac) {
        this.position = position;
        this.description = description;
        this.quantity = quantity;
        this.unitPrice = unitPrice;
        this.discountRate = discountRate;
        this.discountAmount = discountAmount != null ? discountAmount
                : deriveDiscountAmount(quantity, unitPrice, discountRate, lineTotal);
        this.taxRate = taxRate;
        this.taxAmount = taxAmount;
        this.lineTotal = lineTotal != null ? lineTotal
                : deriveLineTotal(quantity, unitPrice, this.discountAmount);
        this.hsnSac = hsnSac;
    }

    void attachTo(Invoice invoice) { this.invoice = invoice; }

    private BigDecimal deriveDiscountAmount(BigDecimal quantity, BigDecimal unitPrice,
                                            BigDecimal discountRate, BigDecimal lineTotal) {
        if (discountRate == null || quantity == null || unitPrice == null) return null;
        BigDecimal gross = quantity.multiply(unitPrice);
        if (lineTotal != null) {
            BigDecimal difference = gross.subtract(lineTotal);
            if (difference.signum() > 0) return difference.setScale(2, RoundingMode.HALF_UP);
        }
        return gross.multiply(discountRate).divide(new BigDecimal("100"), 2, RoundingMode.HALF_UP);
    }

    private BigDecimal deriveLineTotal(BigDecimal quantity, BigDecimal unitPrice, BigDecimal discountAmount) {
        if (quantity == null || unitPrice == null) return null;
        return quantity.multiply(unitPrice).subtract(discountAmount == null ? BigDecimal.ZERO : discountAmount)
                .setScale(2, RoundingMode.HALF_UP);
    }

    public int getPosition() { return position; }
    public String getDescription() { return description; }
    public BigDecimal getQuantity() { return quantity; }
    public BigDecimal getUnitPrice() { return unitPrice; }
    public BigDecimal getDiscountRate() { return discountRate; }
    public BigDecimal getDiscountAmount() { return discountAmount; }
    public BigDecimal getTaxRate() { return taxRate; }
    public BigDecimal getTaxAmount() { return taxAmount; }
    public BigDecimal getLineTotal() { return lineTotal; }
    public String getHsnSac() { return hsnSac; }
}
