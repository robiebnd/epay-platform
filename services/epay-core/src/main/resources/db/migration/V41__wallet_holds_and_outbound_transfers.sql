-- Wallet holds: funds reserved for an in-flight operation. A hold moves money from available to
-- held on the balance projection without touching the ledger. Capturing it posts the journal;
-- releasing it returns the funds to available.
CREATE TABLE epay_wallet.wallet_holds (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    hold_reference VARCHAR(40) NOT NULL UNIQUE,
    wallet_id UUID NOT NULL REFERENCES epay_wallet.wallets(id),
    amount NUMERIC(20,6) NOT NULL CHECK (amount > 0),
    currency_code VARCHAR(3) NOT NULL REFERENCES epay_wallet.currencies(code),
    reason VARCHAR(40) NOT NULL,
    resource_reference VARCHAR(80) NOT NULL,
    status VARCHAR(20) NOT NULL CHECK (status IN ('ACTIVE', 'CAPTURED', 'RELEASED', 'EXPIRED')),
    auto_expire BOOLEAN NOT NULL,
    expires_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    closed_at TIMESTAMPTZ,
    CONSTRAINT ck_hold_expiry CHECK (NOT auto_expire OR expires_at IS NOT NULL)
);
CREATE INDEX ix_wallet_holds_wallet_active ON epay_wallet.wallet_holds (wallet_id) WHERE status = 'ACTIVE';
CREATE INDEX ix_wallet_holds_expiring ON epay_wallet.wallet_holds (expires_at) WHERE status = 'ACTIVE' AND auto_expire;

-- Wallet to bank transfers sent over an external rail. The external call is never part of a
-- database transaction: state is committed before and after it, and any uncertain outcome is
-- recorded as UNKNOWN and resolved by querying the rail, never by guessing.
CREATE TABLE epay_payment.outbound_transfers (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    transfer_reference VARCHAR(40) NOT NULL UNIQUE,
    customer_id UUID NOT NULL,
    wallet_id UUID NOT NULL REFERENCES epay_wallet.wallets(id),
    hold_id UUID REFERENCES epay_wallet.wallet_holds(id),
    rail_code VARCHAR(40) NOT NULL,
    bank_code VARCHAR(20) NOT NULL,
    account_number VARCHAR(40) NOT NULL,
    account_name VARCHAR(120) NOT NULL,
    amount NUMERIC(20,6) NOT NULL CHECK (amount > 0),
    fee_amount NUMERIC(20,6) NOT NULL DEFAULT 0 CHECK (fee_amount >= 0),
    tax_amount NUMERIC(20,6) NOT NULL DEFAULT 0 CHECK (tax_amount >= 0),
    total_amount NUMERIC(20,6) NOT NULL CHECK (total_amount > 0),
    currency_code VARCHAR(3) NOT NULL REFERENCES epay_wallet.currencies(code),
    reference VARCHAR(120),
    status VARCHAR(30) NOT NULL CHECK (status IN ('CREATED', 'REQUIRES_ACTION', 'PROCESSING', 'UNKNOWN',
        'SUCCEEDED', 'FAILED', 'EXPIRED', 'CANCELLED')),
    risk_level VARCHAR(20),
    otp_challenge_id UUID,
    rail_reference VARCHAR(80),
    failure_code VARCHAR(80),
    ledger_transaction_id UUID REFERENCES epay_ledger.transactions(id),
    idempotency_key VARCHAR(100) NOT NULL,
    submit_attempts INTEGER NOT NULL DEFAULT 0,
    query_attempts INTEGER NOT NULL DEFAULT 0,
    next_check_at TIMESTAMPTZ,
    unknown_since TIMESTAMPTZ,
    needs_reconciliation BOOLEAN NOT NULL DEFAULT FALSE,
    expires_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    completed_at TIMESTAMPTZ,
    CONSTRAINT ux_outbound_transfer_idempotency UNIQUE (customer_id, idempotency_key)
);
CREATE INDEX ix_outbound_transfers_due ON epay_payment.outbound_transfers (next_check_at)
    WHERE status IN ('PROCESSING', 'UNKNOWN');
CREATE INDEX ix_outbound_transfers_awaiting ON epay_payment.outbound_transfers (expires_at)
    WHERE status = 'REQUIRES_ACTION';
CREATE INDEX ix_outbound_transfers_customer ON epay_payment.outbound_transfers (customer_id, created_at DESC);

-- Every state change, for audit and support.
CREATE TABLE epay_payment.outbound_transfer_events (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    transfer_id UUID NOT NULL REFERENCES epay_payment.outbound_transfers(id),
    from_status VARCHAR(30),
    to_status VARCHAR(30) NOT NULL,
    detail VARCHAR(200),
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX ix_outbound_transfer_events_transfer ON epay_payment.outbound_transfer_events (transfer_id, created_at);

-- Clearing account for funds owed to the sandbox bank rail, and the bank-transfer fee policy.
INSERT INTO epay_ledger.accounts (account_number, account_name, account_type, owner_type, owner_id, currency_code, status)
SELECT 'EPAY-RAIL-SANDBOX_BANK-USD', 'Sandbox bank rail clearing USD', 'LIABILITY', 'SYSTEM', NULL, 'USD', 'ACTIVE'
WHERE NOT EXISTS (SELECT 1 FROM epay_ledger.accounts WHERE account_number = 'EPAY-RAIL-SANDBOX_BANK-USD');

INSERT INTO epay_payment.fee_policies
    (code, channel, payment_method, currency_code, fixed_fee, percentage_rate, minimum_fee, maximum_fee, tax_rate, active)
SELECT 'BANK_TRANSFER_USD', 'BANK_TRANSFER', 'EPAY_WALLET', 'USD', 0, 1.000000, 0.50, 10.000000, 0, TRUE
WHERE NOT EXISTS (SELECT 1 FROM epay_payment.fee_policies WHERE code = 'BANK_TRANSFER_USD');
