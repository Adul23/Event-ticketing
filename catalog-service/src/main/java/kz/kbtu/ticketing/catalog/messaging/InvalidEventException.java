package kz.kbtu.ticketing.catalog.messaging;

/** A message that can never be processed (missing ids). Not retried: goes straight to the DLT. */
public class InvalidEventException extends RuntimeException {

    public InvalidEventException(String message) {
        super(message);
    }
}
