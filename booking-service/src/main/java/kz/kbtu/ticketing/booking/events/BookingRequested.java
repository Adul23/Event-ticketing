package kz.kbtu.ticketing.booking.events;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Topic bookings.events. Booking -> Catalog: "please hold these seats".
 * eventId is the id of this message; catalogEventId is the concert/match.
 */
public record BookingRequested(UUID eventId, Instant occurredAt, int schemaVersion,
                               UUID bookingId, Long catalogEventId, List<Long> seatIds) {

    public static final int SCHEMA_VERSION = 1;

    public static BookingRequested of(UUID bookingId, Long catalogEventId, List<Long> seatIds) {
        return new BookingRequested(UUID.randomUUID(), Instant.now(), SCHEMA_VERSION,
                bookingId, catalogEventId, List.copyOf(seatIds));
    }
}
