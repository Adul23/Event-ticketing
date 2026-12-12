package kz.kbtu.ticketing.booking.application;

import kz.kbtu.ticketing.booking.domain.Booking;
import kz.kbtu.ticketing.booking.domain.BookingItem;
import kz.kbtu.ticketing.common.events.BookingCancelled;
import kz.kbtu.ticketing.common.events.BookingConfirmed;
import kz.kbtu.ticketing.common.events.BookingRequested;
import kz.kbtu.ticketing.common.events.CancellationReason;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Builds common's event records from a Booking. Fields booking does not know are null:
 * buyerEmail (the JWT has no email claim) and eventTitle (not stored); notification-service
 * already handles both being null.
 */
final class BookingEvents {

    private BookingEvents() {
    }

    static BookingRequested requested(Booking booking) {
        return BookingRequested.of(booking.getId(), booking.getEventId(), seatIds(booking), booking.getBuyerId());
    }

    static BookingConfirmed confirmed(Booking booking) {
        return new BookingConfirmed(UUID.randomUUID(), booking.getId(), booking.getBuyerId(), null,
                booking.getEventId(), null, booking.getEventStartsAt(), seatIds(booking),
                booking.getTotal().amount(), booking.getTotal().currency().getCurrencyCode(),
                Instant.now(), BookingConfirmed.SCHEMA_VERSION);
    }

    static BookingCancelled cancelled(Booking booking, CancellationReason reason) {
        return new BookingCancelled(UUID.randomUUID(), booking.getId(), booking.getBuyerId(), null,
                booking.getEventId(), null, booking.getEventStartsAt(), seatIds(booking),
                booking.getTotal().amount(), booking.getTotal().currency().getCurrencyCode(),
                reason, Instant.now(), BookingCancelled.SCHEMA_VERSION);
    }

    static List<Long> seatIds(Booking booking) {
        return booking.getItems().stream().map(BookingItem::seatId).toList();
    }
}
