package kz.kbtu.ticketing.booking.events;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** Topic bookings.events. Payment captured: Catalog turns the seats HELD -> SOLD. */
public record BookingConfirmed(UUID eventId, Instant occurredAt, int schemaVersion,
                               UUID bookingId, List<Long> seatIds) {

    public static final int SCHEMA_VERSION = 1;

    public static BookingConfirmed of(UUID bookingId, List<Long> seatIds) {
        return new BookingConfirmed(UUID.randomUUID(), Instant.now(), SCHEMA_VERSION,
                bookingId, List.copyOf(seatIds));
    }
}
