package kz.kbtu.ticketing.booking.payment;

/** The payment provider cannot be reached right now. -> 503 + Retry-After by BookingExceptionHandler. */
public class PaymentUnavailableException extends RuntimeException {

    public PaymentUnavailableException(String message) {
        super(message);
    }
}
