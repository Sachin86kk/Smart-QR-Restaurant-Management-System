-- Preserve printed QR tokens, sessions, locks, orders and invoices.
-- Disable the retired optional dining-code flow without dropping legacy schema.
UPDATE tables SET activation_required=0 WHERE activation_required<>0;
UPDATE dining_activation SET expires=0 WHERE expires<>0;
