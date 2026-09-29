CREATE UNIQUE INDEX ux_identity_device_user_identifier ON epay_identity.devices(user_id, device_identifier);
CREATE UNIQUE INDEX ux_identity_session_active_reference ON epay_identity.sessions(session_reference);
CREATE INDEX ix_identity_sessions_user_status ON epay_identity.sessions(user_id, status);
