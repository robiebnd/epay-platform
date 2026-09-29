CREATE TABLE epay_customer.beneficiaries (
 id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
 customer_id UUID NOT NULL REFERENCES epay_customer.customers(id),
 wallet_number VARCHAR(40) NOT NULL REFERENCES epay_wallet.wallets(wallet_number),
 nickname VARCHAR(80) NOT NULL,
 status VARCHAR(30) NOT NULL DEFAULT 'ACTIVE',
 created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
 updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
 CONSTRAINT ux_beneficiary_customer_wallet UNIQUE(customer_id,wallet_number)
);
CREATE INDEX ix_beneficiary_customer ON epay_customer.beneficiaries(customer_id);