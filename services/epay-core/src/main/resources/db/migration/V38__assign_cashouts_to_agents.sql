ALTER TABLE epay_cashout.withdrawal_requests
    ADD COLUMN assigned_agent_id UUID REFERENCES epay_cashout.agents(id);

CREATE INDEX ix_withdrawal_assigned_agent_pending
    ON epay_cashout.withdrawal_requests(assigned_agent_id, status, expires_at);
