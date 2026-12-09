package kz.kbtu.ticketing.booking.domain;

/** What happened to the customer's money. */
public enum PaymentStatus {
    AUTHORIZED, // money reserved at POST /bookings, not taken yet
    CAPTURED,   // money taken (booking CONFIRMED)
    VOIDED,     // reservation released, nothing was taken
    DECLINED,   // capture declined by the provider; the reservation was voided
    REFUNDED    // money taken and given back (customer cancelled a CONFIRMED booking)
}
