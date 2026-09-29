CREATE TABLE epay_payment.refunds (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    refund_number VARCHAR(50) NOT NULL UNIQUE,
    payment_id UUID NOT NULL REFERENCES epay_payment.payments(id),
    transaction_id UUID NOT NULL REFERENCES epay_ledger.transactions(id),
    initiator_id UUID NOT NULL,
    amount NUMERIC(20,6) NOT NULL CHECK (amount > 0),
    currency_code VARCHAR(3) NOT NULL REFERENCES epay_wallet.currencies(code),
    reason VARCHAR(255),
    status VARCHAR(30) NOT NULL,
    idempotency_key VARCHAR(255) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    completed_at TIMESTAMPTZ,
    CONSTRAINT ux_refund_payment_idempotency UNIQUE(payment_id, idempotency_key)
);

CREATE INDEX ix_refunds_payment_id ON epay_payment.refunds(payment_id);
