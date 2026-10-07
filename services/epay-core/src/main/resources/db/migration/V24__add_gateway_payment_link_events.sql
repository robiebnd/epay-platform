ALTER TABLE epay_gateway.checkout_sessions ADD COLUMN IF NOT EXISTS customer_id UUID;
ALTER TABLE epay_gateway.checkout_sessions ADD COLUMN IF NOT EXISTS payment_id UUID;
ALTER TABLE epay_gateway.checkout_sessions ADD COLUMN IF NOT EXISTS risk_status VARCHAR(30);
ALTER TABLE epay_gateway.checkout_sessions ADD COLUMN IF NOT EXISTS rail_status VARCHAR(30);
ALTER TABLE epay_gateway.payment_links ADD COLUMN IF NOT EXISTS customer_reference VARCHAR(120);
CREATE TABLE epay_gateway.payment_events (
 id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
 checkout_session_id UUID NOT NULL REFERENCES epay_gateway.checkout_sessions(id),
 event_reference VARCHAR(100) NOT NULL UNIQUE,
 event_type VARCHAR(80) NOT NULL,
 status VARCHAR(30) NOT NULL,
 payload JSONB NOT NULL,
 created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);