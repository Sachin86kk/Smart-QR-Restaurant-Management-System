CREATE INDEX IF NOT EXISTS orders_created_report_idx ON orders(created);
CREATE INDEX IF NOT EXISTS invoices_created_report_idx ON invoices(created);
CREATE INDEX IF NOT EXISTS invoice_payments_created_report_idx ON invoice_payments(created);
