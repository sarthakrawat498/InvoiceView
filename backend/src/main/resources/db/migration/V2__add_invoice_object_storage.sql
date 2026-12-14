ALTER TABLE invoices
    ADD COLUMN storage_bucket VARCHAR(100),
    ADD COLUMN storage_object_key VARCHAR(1000),
    ADD COLUMN original_file_size BIGINT;

CREATE UNIQUE INDEX idx_invoices_storage_object_key
    ON invoices(storage_bucket, storage_object_key)
    WHERE storage_bucket IS NOT NULL AND storage_object_key IS NOT NULL;
