package kz.kbtu.ticketing.booking.payment;

/** The payment provider cannot be reached right now. Mapped to 503. */
public class PaymentUnavailableException extends RuntimeException {

    public PaymentUnavailableException(String message) {
        super(message);
    }
}
