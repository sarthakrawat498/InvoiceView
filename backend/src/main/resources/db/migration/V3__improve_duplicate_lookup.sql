CREATE INDEX idx_invoices_vendor_name_amount_date
    ON invoices(vendor_name_normalized, grand_total, invoice_date)
    WHERE vendor_name_normalized IS NOT NULL
      AND grand_total IS NOT NULL
      AND invoice_date IS NOT NULL;
