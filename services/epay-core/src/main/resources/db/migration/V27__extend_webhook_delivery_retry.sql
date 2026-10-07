ALTER TABLE epay_gateway.webhook_deliveries
 ADD COLUMN IF NOT EXISTS max_attempts INTEGER NOT NULL DEFAULT 8,
 ADD COLUMN IF NOT EXISTS next_attempt_at TIMESTAMPTZ,
 ADD COLUMN IF NOT EXISTS response_code INTEGER,
 ADD COLUMN IF NOT EXISTS response_body TEXT;
CREATE INDEX IF NOT EXISTS idx_webhook_delivery_retry ON epay_gateway.webhook_deliveries(status,next_attempt_at);