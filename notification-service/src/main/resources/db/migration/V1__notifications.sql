CREATE TABLE notifications (
    id                UUID PRIMARY KEY,
    event_id          UUID NOT NULL,
    event_type        VARCHAR(50) NOT NULL,
    recipient_user_id UUID,
    recipient_email   VARCHAR(255) NOT NULL,
    subject           VARCHAR(200) NOT NULL,
    body              TEXT NOT NULL,
    status            VARCHAR(10) NOT NULL DEFAULT 'PENDING',
    attempts          INT NOT NULL DEFAULT 0,
    last_error        VARCHAR(500),
    next_attempt_at   TIMESTAMPTZ NOT NULL DEFAULT now(),
    is_read           BOOLEAN NOT NULL DEFAULT FALSE,
    created_at        TIMESTAMPTZ NOT NULL DEFAULT now(),
    sent_at           TIMESTAMPTZ,
    CONSTRAINT uq_event_recipient UNIQUE (event_id, recipient_email)
);

CREATE INDEX idx_notifications_user
    ON notifications (recipient_user_id, created_at DESC);

CREATE INDEX idx_notifications_due
    ON notifications (next_attempt_at)
    WHERE status IN ('PENDING', 'FAILED');