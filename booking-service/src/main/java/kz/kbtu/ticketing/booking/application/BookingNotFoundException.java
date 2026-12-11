package kz.kbtu.ticketing.booking.application;

import kz.kbtu.ticketing.common.web.NotFoundException;
import java.util.UUID;

/** -> 404 through common's ApiExceptionHandler. */
public class BookingNotFoundException extends NotFoundException {

    public BookingNotFoundException(UUID id) {
        super("Booking " + id + " not found");
    }
}
