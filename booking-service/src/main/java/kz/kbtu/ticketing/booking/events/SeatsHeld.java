package kz.kbtu.ticketing.booking.events;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** Topic seats.events. Catalog -> Booking: all requested seats are HELD for this booking. */
public record SeatsHeld(UUID eventId, Instant occurredAt, int schemaVersion,
                        UUID bookingId, List<Long> seatIds) {

    public static final int SCHEMA_VERSION = 1;

    public static SeatsHeld of(UUID bookingId, List<Long> seatIds) {
        return new SeatsHeld(UUID.randomUUID(), Instant.now(), SCHEMA_VERSION, bookingId, List.copyOf(seatIds));
    }
}
