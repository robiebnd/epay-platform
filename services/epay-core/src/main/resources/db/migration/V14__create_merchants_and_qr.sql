CREATE SCHEMA IF NOT EXISTS epay_merchant;
CREATE SCHEMA IF NOT EXISTS epay_qr;

CREATE TABLE epay_merchant.merchants (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    merchant_number VARCHAR(40) NOT NULL UNIQUE,
    customer_id UUID,
    legal_name VARCHAR(180) NOT NULL,
    display_name VARCHAR(120) NOT NULL,
    status VARCHAR(30) NOT NULL,
    settlement_currency VARCHAR(3) NOT NULL REFERENCES epay_wallet.currencies(code),
    mcc VARCHAR(4),
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE epay_merchant.terminals (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    merchant_id UUID NOT NULL REFERENCES epay_merchant.merchants(id),
    terminal_number VARCHAR(50) NOT NULL UNIQUE,
    name VARCHAR(120),
    status VARCHAR(30) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE epay_qr.codes (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    merchant_id UUID NOT NULL REFERENCES epay_merchant.merchants(id),
    terminal_id UUID REFERENCES epay_merchant.terminals(id),
    qr_reference VARCHAR(80) NOT NULL UNIQUE,
    payload TEXT NOT NULL,
    mode VARCHAR(20) NOT NULL,
    currency_code VARCHAR(3) NOT NULL REFERENCES epay_wallet.currencies(code),
    fixed_amount NUMERIC(20,6),
    status VARCHAR(30) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    expires_at TIMESTAMPTZ
);

CREATE INDEX ix_qr_merchant_status ON epay_qr.codes(merchant_id,status);