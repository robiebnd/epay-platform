CREATE SCHEMA IF NOT EXISTS epay_cashout;

CREATE TABLE epay_cashout.withdrawal_requests (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    withdrawal_reference VARCHAR(40) NOT NULL UNIQUE,
    customer_id UUID NOT NULL REFERENCES epay_customer.customers(id),
    wallet_id UUID NOT NULL REFERENCES epay_wallet.wallets(id),
    amount NUMERIC(20,6) NOT NULL CHECK (amount > 0),
    currency_code VARCHAR(3) NOT NULL REFERENCES epay_wallet.currencies(code),
    status VARCHAR(30) NOT NULL CHECK (status IN ('PENDING_AGENT','COMPLETED','CANCELLED','EXPIRED')),
    qr_payload VARCHAR(160) NOT NULL,
    idempotency_key VARCHAR(100) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    expires_at TIMESTAMPTZ NOT NULL,
    completed_at TIMESTAMPTZ,
    cancelled_at TIMESTAMPTZ,
    CONSTRAINT ux_withdrawal_customer_idempotency UNIQUE (customer_id, idempotency_key)
);

CREATE INDEX ix_withdrawal_customer_created
    ON epay_cashout.withdrawal_requests(customer_id, created_at DESC);
CREATE INDEX ix_withdrawal_pending_expiry
    ON epay_cashout.withdrawal_requests(status, expires_at);

INSERT INTO epay_ledger.accounts(account_number,account_name,account_type,owner_type,owner_id,currency_code,status)
SELECT 'EPAY-CASHOUT-ESCROW-USD','Customer Cash-out Escrow USD','LIABILITY','SYSTEM',NULL,'USD','ACTIVE'
WHERE NOT EXISTS (SELECT 1 FROM epay_ledger.accounts WHERE account_number='EPAY-CASHOUT-ESCROW-USD');
