package kz.kbtu.ticketing.booking.events;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** Topic bookings.events. Compensation: Catalog makes the seats AVAILABLE again. */
public record BookingCancelled(UUID eventId, Instant occurredAt, int schemaVersion,
                               UUID bookingId, List<Long> seatIds, CancellationReason reason) {

    public static final int SCHEMA_VERSION = 1;

    public static BookingCancelled of(UUID bookingId, List<Long> seatIds, CancellationReason reason) {
        return new BookingCancelled(UUID.randomUUID(), Instant.now(), SCHEMA_VERSION,
                bookingId, List.copyOf(seatIds), reason);
    }
}
