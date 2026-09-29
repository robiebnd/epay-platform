ALTER TABLE epay_identity.users
    ADD COLUMN failed_login_attempts INTEGER NOT NULL DEFAULT 0,
    ADD COLUMN locked_until TIMESTAMPTZ;

ALTER TABLE epay_identity.otp_challenges
    ADD COLUMN device_identifier VARCHAR(255);

CREATE INDEX ix_identity_otp_device ON epay_identity.otp_challenges(user_id, device_identifier, purpose, status);
