CREATE SCHEMA IF NOT EXISTS epay_voucher;

CREATE TABLE epay_voucher.vouchers (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    voucher_reference VARCHAR(40) NOT NULL UNIQUE,
    creator_customer_id UUID NOT NULL REFERENCES epay_customer.customers(id),
    claimed_by_customer_id UUID REFERENCES epay_customer.customers(id),
    amount NUMERIC(20,6) NOT NULL CHECK (amount > 0),
    currency_code VARCHAR(3) NOT NULL REFERENCES epay_wallet.currencies(code),
    password_hash VARCHAR(255) NOT NULL,
    status VARCHAR(20) NOT NULL CHECK (status IN ('ACTIVE','CLAIMED','EXPIRED','CANCELLED','LOCKED')),
    failed_password_attempts SMALLINT NOT NULL DEFAULT 0 CHECK (failed_password_attempts >= 0),
    qr_payload VARCHAR(160) NOT NULL,
    expires_at TIMESTAMPTZ NOT NULL,
    claimed_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT ck_voucher_not_self_claim CHECK (claimed_by_customer_id IS NULL OR claimed_by_customer_id <> creator_customer_id)
);

CREATE INDEX ix_voucher_creator_status ON epay_voucher.vouchers(creator_customer_id, status);
CREATE INDEX ix_voucher_expiry_status ON epay_voucher.vouchers(status, expires_at);

INSERT INTO epay_ledger.accounts(account_number,account_name,account_type,owner_type,owner_id,currency_code,status)
SELECT 'EPAY-VOUCHER-ESCROW-USD','QR Voucher Escrow USD','LIABILITY','SYSTEM',NULL,'USD','ACTIVE'
WHERE NOT EXISTS (SELECT 1 FROM epay_ledger.accounts WHERE account_number='EPAY-VOUCHER-ESCROW-USD');