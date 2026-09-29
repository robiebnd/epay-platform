ALTER TABLE epay_identity.users
    ADD COLUMN failed_transaction_pin_attempts INTEGER NOT NULL DEFAULT 0,
    ADD COLUMN transaction_pin_locked_until TIMESTAMPTZ;
