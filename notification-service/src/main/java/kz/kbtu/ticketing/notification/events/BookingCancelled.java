package kz.kbtu.ticketing.notification.events;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record BookingCancelled(UUID messageId, Instant occurredAt, int schemaVersion,
                               UUID bookingId, String buyerId, String buyerEmail,
                               Long eventId, String eventTitle, Instant startsAt,
                               List<Long> seatIds, BigDecimal amount, String currency,
                               String reason) {
}
