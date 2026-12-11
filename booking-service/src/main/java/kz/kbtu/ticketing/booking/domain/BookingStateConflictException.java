package kz.kbtu.ticketing.booking.domain;

import kz.kbtu.ticketing.common.web.ConflictException;

/**
 * The action is not allowed in the booking's current state
 * (wrong status, cancel less than 24 h before start). -> 409 through common's ApiExceptionHandler.
 */
public class BookingStateConflictException extends ConflictException {

    public BookingStateConflictException(String message) {
        super(message);
    }
}
