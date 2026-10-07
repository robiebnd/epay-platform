CREATE TABLE epay_payment.fee_policies (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    code VARCHAR(60) NOT NULL UNIQUE,
    channel VARCHAR(30) NOT NULL,
    payment_method VARCHAR(40) NOT NULL,
    currency_code VARCHAR(3) NOT NULL REFERENCES epay_wallet.currencies(code),
    fixed_fee NUMERIC(20,6) NOT NULL DEFAULT 0 CHECK (fixed_fee >= 0),
    percentage_rate NUMERIC(12,6) NOT NULL DEFAULT 0 CHECK (percentage_rate >= 0),
    minimum_fee NUMERIC(20,6) NOT NULL DEFAULT 0 CHECK (minimum_fee >= 0),
    maximum_fee NUMERIC(20,6),
    tax_rate NUMERIC(12,6) NOT NULL DEFAULT 0 CHECK (tax_rate >= 0),
    active BOOLEAN NOT NULL DEFAULT TRUE,
    effective_from TIMESTAMPTZ NOT NULL DEFAULT now(),
    effective_to TIMESTAMPTZ
);

CREATE INDEX ix_fee_policy_lookup
    ON epay_payment.fee_policies(channel,payment_method,currency_code,active,effective_from);

INSERT INTO epay_ledger.accounts
    (account_number,account_name,account_type,owner_type,owner_id,currency_code,status)
SELECT 'EPAY-FEE-USD','e-Pay Transfer Fee Revenue','REVENUE','EPAY',NULL,'USD','ACTIVE'
WHERE NOT EXISTS (
    SELECT 1 FROM epay_ledger.accounts WHERE account_number='EPAY-FEE-USD'
);

INSERT INTO epay_ledger.accounts
    (account_number,account_name,account_type,owner_type,owner_id,currency_code,status)
SELECT 'EPAY-TAX-USD','e-Pay Tax Payable','LIABILITY','EPAY',NULL,'USD','ACTIVE'
WHERE NOT EXISTS (
    SELECT 1 FROM epay_ledger.accounts WHERE account_number='EPAY-TAX-USD'
);

INSERT INTO epay_payment.fee_policies
    (code,channel,payment_method,currency_code,fixed_fee,percentage_rate,minimum_fee,maximum_fee,tax_rate,active)
SELECT 'P2P_TRANSFER_USD','WALLET','EPAY_WALLET','USD',0,1.000000,0.500000,5.000000,0,TRUE
WHERE NOT EXISTS (
    SELECT 1 FROM epay_payment.fee_policies WHERE code='P2P_TRANSFER_USD'
);
