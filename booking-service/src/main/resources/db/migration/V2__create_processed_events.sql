-- Idempotent Kafka consumer: insert the eventId first with ON CONFLICT DO NOTHING.
-- 0 rows inserted means we already processed this event, so we skip it.
CREATE TABLE processed_events (
    event_id     UUID        PRIMARY KEY,
    event_type   VARCHAR(64) NOT NULL,
    processed_at TIMESTAMPTZ NOT NULL DEFAULT now()
);
