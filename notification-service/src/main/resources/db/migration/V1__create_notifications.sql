CREATE TABLE notifications (
    id              UUID          PRIMARY KEY,
    recipient_id    VARCHAR(64)   NOT NULL,
    recipient_email VARCHAR(254),
    booking_id      UUID          NOT NULL,
    type            VARCHAR(20)   NOT NULL,
    status          VARCHAR(20)   NOT NULL,
    subject         VARCHAR(200)  NOT NULL,
    body            VARCHAR(2000) NOT NULL,
    scheduled_at    TIMESTAMPTZ   NOT NULL,
    sent_at         TIMESTAMPTZ,
    read_at         TIMESTAMPTZ,
    created_at      TIMESTAMPTZ   NOT NULL,
    version         BIGINT        NOT NULL DEFAULT 0,
    CONSTRAINT ck_notifications_type   CHECK (type IN ('BOOKING_CONFIRMED', 'BOOKING_CANCELLED', 'REMINDER')),
    CONSTRAINT ck_notifications_status CHECK (status IN ('PENDING', 'SENT', 'FAILED', 'CANCELLED')),
    CONSTRAINT uq_notifications_booking_type UNIQUE (booking_id, type)
);

CREATE INDEX ix_notifications_recipient_created ON notifications (recipient_id, created_at DESC);
CREATE INDEX ix_notifications_due ON notifications (scheduled_at) WHERE status = 'PENDING';

CREATE TABLE deliveries (
    id              BIGINT        GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    notification_id UUID          NOT NULL REFERENCES notifications (id),
    attempt_no      INT           NOT NULL,
    channel         VARCHAR(20)   NOT NULL,
    outcome         VARCHAR(20)   NOT NULL,
    error           VARCHAR(500),
    attempted_at    TIMESTAMPTZ   NOT NULL,
    CONSTRAINT ck_deliveries_outcome CHECK (outcome IN ('SUCCESS', 'FAILURE')),
    CONSTRAINT ck_deliveries_attempt CHECK (attempt_no >= 1),
    CONSTRAINT uq_deliveries_attempt UNIQUE (notification_id, attempt_no)
);

CREATE INDEX ix_deliveries_notification ON deliveries (notification_id);
