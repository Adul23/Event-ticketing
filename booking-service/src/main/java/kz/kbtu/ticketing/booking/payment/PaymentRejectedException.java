package kz.kbtu.ticketing.booking.payment;

/** The card cannot be used (malformed, expired). Mapped to 422; no booking is created. */
public class PaymentRejectedException extends RuntimeException {

    public PaymentRejectedException(String message) {
        super(message);
    }
}
