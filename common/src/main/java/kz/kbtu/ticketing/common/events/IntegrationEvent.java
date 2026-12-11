package kz.kbtu.ticketing.common.events;

import java.time.Instant;
import java.util.UUID;

/** What every message on bookings.events and seats.events has. */
public interface IntegrationEvent {

    /** Id of this message, the idempotency key. */
    UUID messageId();

    /** Also the Kafka record key. */
    UUID bookingId();

    Instant occurredAt();

    int schemaVersion();
}
