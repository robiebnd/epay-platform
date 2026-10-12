CREATE TABLE epay_cashout.agents (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id UUID NOT NULL UNIQUE REFERENCES epay_identity.users(id),
    agent_number VARCHAR(40) NOT NULL UNIQUE,
    display_name VARCHAR(120) NOT NULL,
    status VARCHAR(20) NOT NULL CHECK (status IN ('ACTIVE','SUSPENDED')),
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

ALTER TABLE epay_cashout.withdrawal_requests
    ADD COLUMN completed_by_agent_id UUID REFERENCES epay_cashout.agents(id);

CREATE INDEX ix_withdrawal_pending_agent
    ON epay_cashout.withdrawal_requests(status, expires_at);

INSERT INTO epay_ledger.accounts(account_number,account_name,account_type,owner_type,owner_id,currency_code,status)
SELECT 'EPAY-CASHOUT-DISBURSED-USD','Sandbox Cash Disbursement Clearing USD','ASSET','SYSTEM',NULL,'USD','ACTIVE'
WHERE NOT EXISTS (SELECT 1 FROM epay_ledger.accounts WHERE account_number='EPAY-CASHOUT-DISBURSED-USD');
