package kz.kbtu.ticketing.common.events;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Topic bookings.events. Payment captured. Catalog: seats HELD -> SOLD. Notification: confirmation
 * message, so the buyer and event fields are here too (Notification has no other way to get them).
 * Catalog only reads bookingId and seatIds.
 */
public record BookingConfirmed(UUID messageId, UUID bookingId, String buyerId, String buyerEmail,
                               Long eventId, String eventTitle, Instant startsAt,
                               List<Long> seatIds, BigDecimal amount, String currency,
                               Instant occurredAt, int schemaVersion) implements IntegrationEvent {

    public static final int SCHEMA_VERSION = 1;

    public BookingConfirmed {
        seatIds = seatIds == null ? List.of() : List.copyOf(seatIds);
    }
}
