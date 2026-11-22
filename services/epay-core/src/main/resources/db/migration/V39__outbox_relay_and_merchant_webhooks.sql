-- Outbox relay: retry scheduling and dead-lettering for events written in the same
-- transaction as the money movement they describe.
ALTER TABLE epay_audit.outbox_events
    ADD COLUMN IF NOT EXISTS next_attempt_at TIMESTAMPTZ,
    ADD COLUMN IF NOT EXISTS last_error TEXT;

CREATE INDEX IF NOT EXISTS ix_outbox_due
    ON epay_audit.outbox_events (created_at)
    WHERE status = 'PENDING';

-- Merchant webhook endpoints. The signing secret must be recoverable to compute HMACs, so it is
-- stored encrypted (AES-256-GCM, key from the deployment's secret store), never hashed or plain.
CREATE TABLE epay_gateway.webhook_endpoints (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    endpoint_reference VARCHAR(40) NOT NULL UNIQUE,
    merchant_id UUID NOT NULL REFERENCES epay_merchant.merchants(id),
    url VARCHAR(500) NOT NULL,
    secret_ciphertext TEXT NOT NULL,
    secret_hint VARCHAR(12) NOT NULL,
    status VARCHAR(20) NOT NULL CHECK (status IN ('ACTIVE', 'DISABLED')),
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    disabled_at TIMESTAMPTZ
);
CREATE INDEX ix_webhook_endpoints_merchant ON epay_gateway.webhook_endpoints (merchant_id, status);

-- One delivery per (endpoint, event). Thin, versioned payload; retried with backoff.
CREATE TABLE epay_gateway.event_deliveries (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    endpoint_id UUID NOT NULL REFERENCES epay_gateway.webhook_endpoints(id),
    event_id UUID NOT NULL,
    event_type VARCHAR(120) NOT NULL,
    payload JSONB NOT NULL,
    status VARCHAR(20) NOT NULL CHECK (status IN ('PENDING', 'DELIVERED', 'FAILED')),
    attempts INTEGER NOT NULL DEFAULT 0,
    max_attempts INTEGER NOT NULL DEFAULT 12,
    next_attempt_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    last_response_code INTEGER,
    last_error TEXT,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    delivered_at TIMESTAMPTZ,
    CONSTRAINT uq_event_delivery UNIQUE (endpoint_id, event_id)
);
CREATE INDEX ix_event_deliveries_due
    ON epay_gateway.event_deliveries (next_attempt_at)
    WHERE status = 'PENDING';
