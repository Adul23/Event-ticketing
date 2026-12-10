package kz.kbtu.ticketing.booking.domain;

/**
 * The action is not allowed in the booking's current state
 * (wrong status, cancel less than 24 h before start). Mapped to 409 by the web layer.
 */
public class BookingStateConflictException extends RuntimeException {

    public BookingStateConflictException(String message) {
        super(message);
    }
}
