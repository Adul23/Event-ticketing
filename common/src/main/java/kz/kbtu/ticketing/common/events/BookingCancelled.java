package kz.kbtu.ticketing.common.events;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Topic bookings.events. The booking will not happen (any more). What Catalog does depends on
 * {@link #reason()}: see {@link CancellationReason}. Catalog only reads bookingId, seatIds and reason.
 */
public record BookingCancelled(UUID messageId, UUID bookingId, String buyerId, String buyerEmail,
                               Long eventId, String eventTitle, Instant startsAt,
                               List<Long> seatIds, BigDecimal amount, String currency,
                               CancellationReason reason, Instant occurredAt, int schemaVersion)
        implements IntegrationEvent {

    public static final int SCHEMA_VERSION = 1;

    public BookingCancelled {
        seatIds = seatIds == null ? List.of() : List.copyOf(seatIds);
    }
}
