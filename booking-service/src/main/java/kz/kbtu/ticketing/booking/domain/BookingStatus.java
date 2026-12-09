package kz.kbtu.ticketing.booking.domain;

/** Lifecycle of a booking. Only methods on {@link Booking} change it. */
public enum BookingStatus {
    PENDING,    // saved, waiting for Catalog to hold the seats
    CONFIRMED,  // seats held and payment captured
    REJECTED,   // Catalog could not hold the seats
    CANCELLED   // payment declined, or cancelled by the customer
}
