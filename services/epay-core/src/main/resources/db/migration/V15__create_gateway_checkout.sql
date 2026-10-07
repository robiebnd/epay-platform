CREATE SCHEMA IF NOT EXISTS epay_gateway;

CREATE TABLE epay_gateway.checkout_sessions (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    checkout_reference VARCHAR(80) NOT NULL UNIQUE,
    merchant_id UUID NOT NULL REFERENCES epay_merchant.merchants(id),
    amount NUMERIC(20,6) NOT NULL CHECK (amount > 0),
    currency_code VARCHAR(3) NOT NULL REFERENCES epay_wallet.currencies(code),
    fee_amount NUMERIC(20,6) NOT NULL DEFAULT 0,
    tax_amount NUMERIC(20,6) NOT NULL DEFAULT 0,
    total_amount NUMERIC(20,6) NOT NULL,
    status VARCHAR(30) NOT NULL,
    success_url VARCHAR(500),
    cancel_url VARCHAR(500),
    webhook_url VARCHAR(500),
    idempotency_key VARCHAR(255) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    expires_at TIMESTAMPTZ,
    completed_at TIMESTAMPTZ
);

CREATE UNIQUE INDEX ux_checkout_merchant_idempotency
ON epay_gateway.checkout_sessions(merchant_id,idempotency_key);

CREATE TABLE epay_gateway.webhook_deliveries (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    checkout_session_id UUID NOT NULL REFERENCES epay_gateway.checkout_sessions(id),
    event_type VARCHAR(100) NOT NULL,
    endpoint VARCHAR(500) NOT NULL,
    payload JSONB NOT NULL,
    status VARCHAR(30) NOT NULL,
    attempts INTEGER NOT NULL DEFAULT 0,
    last_attempt_at TIMESTAMPTZ,
    delivered_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);