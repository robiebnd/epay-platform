CREATE SCHEMA IF NOT EXISTS epay_settlement;
CREATE TABLE epay_settlement.batches (
 id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
 batch_reference VARCHAR(80) NOT NULL UNIQUE,
 currency_code VARCHAR(3) NOT NULL REFERENCES epay_wallet.currencies(code),
 gross_amount NUMERIC(20,6) NOT NULL DEFAULT 0,
 fee_amount NUMERIC(20,6) NOT NULL DEFAULT 0,
 net_amount NUMERIC(20,6) NOT NULL DEFAULT 0,
 item_count INTEGER NOT NULL DEFAULT 0,
 status VARCHAR(30) NOT NULL,
 period_start TIMESTAMPTZ NOT NULL,
 period_end TIMESTAMPTZ NOT NULL,
 created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
 completed_at TIMESTAMPTZ
);
CREATE TABLE epay_settlement.exceptions (
 id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
 exception_reference VARCHAR(80) NOT NULL UNIQUE,
 batch_id UUID REFERENCES epay_settlement.batches(id),
 transaction_id UUID,
 exception_type VARCHAR(80) NOT NULL,
 expected_amount NUMERIC(20,6),
 actual_amount NUMERIC(20,6),
 status VARCHAR(30) NOT NULL,
 details JSONB,
 created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
 resolved_at TIMESTAMPTZ
);