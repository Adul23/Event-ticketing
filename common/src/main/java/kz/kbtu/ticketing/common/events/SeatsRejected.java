package kz.kbtu.ticketing.common.events;

import java.time.Instant;
import java.util.UUID;

/** Topic seats.events. Catalog -> Booking: nothing was held (all or nothing). */
public record SeatsRejected(UUID messageId, UUID bookingId, RejectionReason reason, Instant occurredAt,
                            int schemaVersion) implements IntegrationEvent {

    public static final int SCHEMA_VERSION = 1;

    public static SeatsRejected of(UUID bookingId, RejectionReason reason) {
        return new SeatsRejected(UUID.randomUUID(), bookingId, reason, Instant.now(), SCHEMA_VERSION);
    }
}
