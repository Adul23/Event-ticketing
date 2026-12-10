package kz.kbtu.ticketing.booking.domain;

/** The request breaks a business rule (e.g. more than 6 seats). Mapped to 422 by the web layer. */
public class BookingRuleViolationException extends RuntimeException {

    public BookingRuleViolationException(String message) {
        super(message);
    }
}
