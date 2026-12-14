ALTER TABLE invoice_line_items
    ADD COLUMN discount_rate NUMERIC(7, 4),
    ADD COLUMN discount_amount NUMERIC(19, 2);
