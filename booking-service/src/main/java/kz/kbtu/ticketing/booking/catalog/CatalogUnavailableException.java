package kz.kbtu.ticketing.booking.catalog;

/**
 * Catalog answered 5xx, timed out, or the circuit breaker is open and there is no cached snapshot.
 * -> 503 + Retry-After (BookingExceptionHandler). Counted as a failure by the breaker, retried by @Retry.
 */
public class CatalogUnavailableException extends RuntimeException {

    public CatalogUnavailableException(String message, Throwable cause) {
        super(message, cause);
    }
}
