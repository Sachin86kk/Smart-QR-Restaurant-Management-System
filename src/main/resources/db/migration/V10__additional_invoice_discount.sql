ALTER TABLE invoices ADD COLUMN extra_discount_bps INTEGER NOT NULL DEFAULT 0 CHECK(extra_discount_bps BETWEEN 0 AND 9999),
 ADD COLUMN extra_discount_amount BIGINT NOT NULL DEFAULT 0 CHECK(extra_discount_amount>=0 AND extra_discount_amount<=discount_amount),
 ADD COLUMN extra_discount_by TEXT NOT NULL DEFAULT '';
