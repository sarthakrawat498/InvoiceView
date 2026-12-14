CREATE TABLE invoices (
    id UUID PRIMARY KEY,
    batch_id UUID NOT NULL,
    original_filename VARCHAR(255) NOT NULL,
    content_type VARCHAR(100) NOT NULL,
    status VARCHAR(30) NOT NULL,
    vendor_name VARCHAR(255),
    vendor_name_normalized VARCHAR(255),
    vendor_gstin VARCHAR(15),
    invoice_number VARCHAR(255),
    invoice_number_normalized VARCHAR(255),
    invoice_date DATE,
    due_date DATE,
    purchase_order_number VARCHAR(255),
    currency VARCHAR(3),
    subtotal NUMERIC(19, 2),
    discount_total NUMERIC(19, 2),
    tax_total NUMERIC(19, 2),
    grand_total NUMERIC(19, 2),
    raw_extraction JSONB,
    model_name VARCHAR(255),
    failure_reason VARCHAR(1000),
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    version BIGINT NOT NULL DEFAULT 0
);

CREATE TABLE invoice_line_items (
    id UUID PRIMARY KEY,
    invoice_id UUID NOT NULL REFERENCES invoices(id) ON DELETE CASCADE,
    position INTEGER NOT NULL,
    description VARCHAR(1000),
    quantity NUMERIC(19, 4),
    unit_price NUMERIC(19, 4),
    tax_rate NUMERIC(7, 4),
    tax_amount NUMERIC(19, 2),
    line_total NUMERIC(19, 2),
    hsn_sac VARCHAR(20)
);

CREATE TABLE validation_issues (
    id UUID PRIMARY KEY,
    invoice_id UUID NOT NULL REFERENCES invoices(id) ON DELETE CASCADE,
    severity VARCHAR(10) NOT NULL,
    field_name VARCHAR(100),
    code VARCHAR(100) NOT NULL,
    message VARCHAR(1000) NOT NULL
);

CREATE INDEX idx_invoices_batch ON invoices(batch_id);
CREATE INDEX idx_invoices_vendor_invoice_number
    ON invoices(vendor_gstin, invoice_number_normalized)
    WHERE vendor_gstin IS NOT NULL AND invoice_number_normalized IS NOT NULL;
CREATE INDEX idx_invoices_vendor_name_invoice_number
    ON invoices(vendor_name_normalized, invoice_number_normalized)
    WHERE vendor_name_normalized IS NOT NULL AND invoice_number_normalized IS NOT NULL;
CREATE INDEX idx_invoices_vendor_amount_date
    ON invoices(vendor_gstin, grand_total, invoice_date)
    WHERE vendor_gstin IS NOT NULL;
