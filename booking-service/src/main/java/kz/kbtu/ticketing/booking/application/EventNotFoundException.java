package kz.kbtu.ticketing.booking.application;

import kz.kbtu.ticketing.common.web.NotFoundException;

/** Catalog answered 404 for the event. -> 404 through common's ApiExceptionHandler. */
public class EventNotFoundException extends NotFoundException {

    public EventNotFoundException(Long eventId) {
        super("Event " + eventId + " not found");
    }
}
