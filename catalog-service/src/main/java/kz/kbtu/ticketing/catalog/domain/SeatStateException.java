package kz.kbtu.ticketing.catalog.domain;

import kz.kbtu.ticketing.common.web.ConflictException;

/** A seat transition that the state machine does not allow. */
public class SeatStateException extends ConflictException {

    public SeatStateException(String message) {
        super(message);
    }
}
