package kz.kbtu.ticketing.booking.events;

import java.time.Instant;
import java.util.UUID;

/** Topic seats.events. Catalog -> Booking: at least one seat was not available, nothing is held. */
public record SeatsRejected(UUID eventId, Instant occurredAt, int schemaVersion,
                            UUID bookingId, String reason) {

    public static final int SCHEMA_VERSION = 1;

    public static SeatsRejected of(UUID bookingId, String reason) {
        return new SeatsRejected(UUID.randomUUID(), Instant.now(), SCHEMA_VERSION, bookingId, reason);
    }
}
