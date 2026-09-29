CREATE TABLE epay_ledger.sandbox_fundings (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    funding_number VARCHAR(50) NOT NULL UNIQUE,
    customer_id UUID NOT NULL,
    wallet_id UUID NOT NULL REFERENCES epay_wallet.wallets(id),
    amount NUMERIC(20,6) NOT NULL CHECK (amount > 0),
    currency_code VARCHAR(3) NOT NULL REFERENCES epay_wallet.currencies(code),
    idempotency_key VARCHAR(255) NOT NULL,
    transaction_id UUID NOT NULL REFERENCES epay_ledger.transactions(id),
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT ux_sandbox_funding_customer_key UNIQUE(customer_id, idempotency_key)
);

INSERT INTO epay_ledger.accounts (
    account_number, account_name, account_type, owner_type, owner_id, currency_code, status
)
VALUES (
    'SYS-SANDBOX-USD', 'e-Pay Sandbox Funding Reserve', 'ASSET', 'SYSTEM', NULL, 'USD', 'ACTIVE'
)
ON CONFLICT (account_number) DO NOTHING;
