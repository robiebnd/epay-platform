CREATE TABLE epay_settlement.items (
 id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
 batch_id UUID NOT NULL REFERENCES epay_settlement.batches(id),
 payment_id UUID NOT NULL REFERENCES epay_payment.payments(id),
 payment_number VARCHAR(80) NOT NULL,
 amount NUMERIC(20,6) NOT NULL,
 fee_amount NUMERIC(20,6) NOT NULL DEFAULT 0,
 net_amount NUMERIC(20,6) NOT NULL,
 currency_code VARCHAR(3) NOT NULL REFERENCES epay_wallet.currencies(code),
 status VARCHAR(30) NOT NULL DEFAULT 'PENDING',
 created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
 settled_at TIMESTAMPTZ,
 UNIQUE(batch_id,payment_id)
);
CREATE INDEX idx_settlement_items_payment ON epay_settlement.items(payment_id);
CREATE INDEX idx_settlement_items_batch ON epay_settlement.items(batch_id);