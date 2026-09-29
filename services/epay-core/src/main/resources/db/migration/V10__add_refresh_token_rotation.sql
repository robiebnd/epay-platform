ALTER TABLE epay_identity.sessions
    ADD COLUMN refresh_token_hash VARCHAR(128),
    ADD COLUMN refresh_expires_at TIMESTAMPTZ;

CREATE UNIQUE INDEX ux_identity_session_refresh_hash
ON epay_identity.sessions(refresh_token_hash)
WHERE refresh_token_hash IS NOT NULL;
