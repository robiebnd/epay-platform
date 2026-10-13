CREATE SCHEMA IF NOT EXISTS epay_notification;

CREATE TABLE epay_notification.notifications (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id UUID NOT NULL REFERENCES epay_identity.users(id),
    title VARCHAR(120) NOT NULL,
    message VARCHAR(500) NOT NULL,
    category VARCHAR(40) NOT NULL,
    resource_type VARCHAR(40),
    resource_id UUID,
    read_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX ix_notifications_user_created
    ON epay_notification.notifications(user_id, created_at DESC);
CREATE INDEX ix_notifications_user_unread
    ON epay_notification.notifications(user_id, read_at)
    WHERE read_at IS NULL;
