-- Transactional outbox for seats.events (SeatsHeld / SeatsRejected).
CREATE TABLE outbox_messages (
    id           BIGINT       GENERATED ALWAYS AS IDENTITY PRIMARY KEY,  -- send order
    topic        VARCHAR(100) NOT NULL,
    message_key  VARCHAR(64)  NOT NULL,                                  -- bookingId
    message_type VARCHAR(200) NOT NULL,                                  -- __TypeId__ header
    payload      TEXT         NOT NULL,                                  -- JSON
    created_at   TIMESTAMPTZ  NOT NULL,
    published_at TIMESTAMPTZ
);

-- the relay only ever looks at unsent rows
CREATE INDEX ix_outbox_unpublished ON outbox_messages (id) WHERE published_at IS NULL;
