package kz.kbtu.ticketing.booking.application;

/** Catalog answered 404 for the event. Mapped to 404. */
public class EventNotFoundException extends RuntimeException {

    public EventNotFoundException(Long eventId) {
        super("Event " + eventId + " not found");
    }
}
