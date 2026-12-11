package kz.kbtu.ticketing.common.events;

/** Topic names. Dead-letter topics are the source topic + {@link #DLT_SUFFIX}. */
public final class Topics {

    /** Booking -> Catalog, Notification: BookingRequested, BookingConfirmed, BookingCancelled. */
    public static final String BOOKINGS = "bookings.events";

    /** Catalog -> Booking: SeatsHeld, SeatsRejected. */
    public static final String SEATS = "seats.events";

    public static final String DLT_SUFFIX = ".DLT";
    public static final String BOOKINGS_DLT = BOOKINGS + DLT_SUFFIX;
    public static final String SEATS_DLT = SEATS + DLT_SUFFIX;

    /** Header with the message type, the same one Spring Kafka's JsonSerializer writes. */
    public static final String TYPE_HEADER = "__TypeId__";

    private Topics() {
    }
}
