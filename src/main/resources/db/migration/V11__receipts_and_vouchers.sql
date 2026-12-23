ALTER TABLE invoices ADD COLUMN closed_at BIGINT, ADD COLUMN voucher_code TEXT NOT NULL DEFAULT '';
ALTER TABLE discount_offers ADD COLUMN voucher_code TEXT NOT NULL DEFAULT '';
CREATE UNIQUE INDEX discount_voucher_code_unique ON discount_offers(voucher_code) WHERE voucher_code<>'';
ALTER TABLE dining_discounts ADD COLUMN voucher_code TEXT NOT NULL DEFAULT '';
CREATE INDEX invoices_guest_receipt_idx ON invoices(guest);
