-- Booking aggregate: bookings (1) -> booking_items (N).
-- Card data rule: never the card number, CVV or expiry. Only last4 + HMAC-SHA256 fingerprint.

CREATE TABLE bookings (
    id                UUID          PRIMARY KEY,          -- created in the domain; also the Kafka key
    buyer_id          VARCHAR(64)   NOT NULL,             -- JWT "sub" as is (needed for ownership checks)
    event_id          BIGINT        NOT NULL,             -- catalog event id (type to agree with C)
    event_starts_at   TIMESTAMPTZ   NOT NULL,             -- copied from catalog, for the 24 h cancel rule
    status            VARCHAR(20)   NOT NULL,
    status_reason     VARCHAR(255),                       -- e.g. SEATS_TAKEN, PAYMENT_DECLINED
    total_amount      NUMERIC(12,2) NOT NULL,
    currency          CHAR(3)       NOT NULL,
    card_last4        CHAR(4)       NOT NULL,
    card_fingerprint  VARCHAR(64)   NOT NULL,             -- HMAC-SHA256(cardNumber) as hex, key APP_CARD_HMAC_KEY
    payment_reference VARCHAR(64)   NOT NULL,             -- id returned by PaymentProvider.authorize(), not card data
    payment_status    VARCHAR(20)   NOT NULL,             -- AUTHORIZED -> CAPTURED | VOIDED | DECLINED; CAPTURED -> REFUNDED
    created_at        TIMESTAMPTZ   NOT NULL,
    updated_at        TIMESTAMPTZ   NOT NULL,
    version           BIGINT        NOT NULL DEFAULT 0,   -- @Version, optimistic locking
    CONSTRAINT ck_bookings_status CHECK (status IN ('PENDING', 'CONFIRMED', 'REJECTED', 'CANCELLED')),
    CONSTRAINT ck_bookings_payment_status
        CHECK (payment_status IN ('AUTHORIZED', 'CAPTURED', 'VOIDED', 'DECLINED', 'REFUNDED')),
    CONSTRAINT ck_bookings_total  CHECK (total_amount >= 0),
    CONSTRAINT ck_bookings_last4  CHECK (card_last4 ~ '^[0-9]{4}$')
);

-- "my bookings, newest first, paged" and the filters of GET /api/v1/bookings
CREATE INDEX ix_bookings_buyer_created ON bookings (buyer_id, created_at DESC);
CREATE INDEX ix_bookings_event         ON bookings (event_id);
CREATE INDEX ix_bookings_status        ON bookings (status);

CREATE TABLE booking_items (
    id           BIGINT        GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    booking_id   UUID          NOT NULL REFERENCES bookings (id),
    seat_id      BIGINT        NOT NULL,                  -- catalog seat id (type to agree with C)
    seat_label   VARCHAR(32)   NOT NULL,                  -- e.g. "A-12", copied for display
    price_amount NUMERIC(12,2) NOT NULL,                  -- currency is the booking's currency
    CONSTRAINT ck_booking_items_price CHECK (price_amount >= 0),
    CONSTRAINT uq_booking_items_seat  UNIQUE (booking_id, seat_id)
);

CREATE INDEX ix_booking_items_booking ON booking_items (booking_id);
