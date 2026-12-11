package kz.kbtu.ticketing.common.events;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** Topic seats.events. Catalog -> Booking: every requested seat is now HELD for this booking. */
public record SeatsHeld(UUID messageId, UUID bookingId, List<Long> seatIds, Instant occurredAt, int schemaVersion)
        implements IntegrationEvent {

    public static final int SCHEMA_VERSION = 1;

    public SeatsHeld {
        seatIds = seatIds == null ? List.of() : List.copyOf(seatIds);
    }

    public static SeatsHeld of(UUID bookingId, List<Long> seatIds) {
        return new SeatsHeld(UUID.randomUUID(), bookingId, seatIds, Instant.now(), SCHEMA_VERSION);
    }
}
