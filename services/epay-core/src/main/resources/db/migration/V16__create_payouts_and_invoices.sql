CREATE SCHEMA IF NOT EXISTS epay_business;

CREATE TABLE epay_business.payouts (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    payout_reference VARCHAR(80) NOT NULL UNIQUE,
    merchant_id UUID NOT NULL REFERENCES epay_merchant.merchants(id),
    destination_type VARCHAR(30) NOT NULL,
    destination_reference VARCHAR(160) NOT NULL,
    amount NUMERIC(20,6) NOT NULL CHECK (amount > 0),
    currency_code VARCHAR(3) NOT NULL REFERENCES epay_wallet.currencies(code),
    fee_amount NUMERIC(20,6) NOT NULL DEFAULT 0,
    status VARCHAR(30) NOT NULL,
    idempotency_key VARCHAR(255) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    completed_at TIMESTAMPTZ
);

CREATE UNIQUE INDEX ux_payout_merchant_idempotency
ON epay_business.payouts(merchant_id,idempotency_key);

CREATE TABLE epay_business.invoices (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    invoice_number VARCHAR(80) NOT NULL UNIQUE,
    merchant_id UUID NOT NULL REFERENCES epay_merchant.merchants(id),
    customer_reference VARCHAR(120),
    description VARCHAR(255),
    amount NUMERIC(20,6) NOT NULL CHECK (amount > 0),
    currency_code VARCHAR(3) NOT NULL REFERENCES epay_wallet.currencies(code),
    status VARCHAR(30) NOT NULL,
    checkout_reference VARCHAR(80),
    due_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    paid_at TIMESTAMPTZ
);

CREATE INDEX ix_invoice_merchant_status ON epay_business.invoices(merchant_id,status);