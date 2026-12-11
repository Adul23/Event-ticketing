-- Idempotent Kafka consumer: insert the messageId first with ON CONFLICT DO NOTHING.
-- 0 rows inserted means the message was already handled, so it is skipped.
CREATE TABLE processed_events (
    message_id   UUID        PRIMARY KEY,
    message_type VARCHAR(64) NOT NULL,
    processed_at TIMESTAMPTZ NOT NULL DEFAULT now()
);
