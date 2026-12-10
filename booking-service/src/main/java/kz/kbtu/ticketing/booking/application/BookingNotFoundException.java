package kz.kbtu.ticketing.booking.application;

import java.util.UUID;

/** Mapped to 404. */
public class BookingNotFoundException extends RuntimeException {

    public BookingNotFoundException(UUID id) {
        super("Booking " + id + " not found");
    }
}
