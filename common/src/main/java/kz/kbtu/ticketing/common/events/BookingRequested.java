package kz.kbtu.ticketing.common.events;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Topic bookings.events. Booking -> Catalog: "hold these seats for this booking".
 * Catalog holds all of them or none and answers with {@link SeatsHeld} or {@link SeatsRejected}.
 *
 * @param eventId the catalog event (concert), not the id of this message
 * @param buyerId JWT "sub" of the customer
 */
public record BookingRequested(UUID messageId, UUID bookingId, Long eventId, List<Long> seatIds,
                               String buyerId, Instant occurredAt, int schemaVersion)
        implements IntegrationEvent {

    public static final int SCHEMA_VERSION = 1;

    public BookingRequested {
        seatIds = seatIds == null ? List.of() : List.copyOf(seatIds);
    }

    public static BookingRequested of(UUID bookingId, Long eventId, List<Long> seatIds, String buyerId) {
        return new BookingRequested(UUID.randomUUID(), bookingId, eventId, seatIds, buyerId,
                Instant.now(), SCHEMA_VERSION);
    }
}
