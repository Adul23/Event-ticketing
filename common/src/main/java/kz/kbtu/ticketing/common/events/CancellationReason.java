package kz.kbtu.ticketing.common.events;

/** Why a booking was cancelled, so Catalog knows what to do with the seats. */
public enum CancellationReason {
    /** Seats were HELD: Catalog makes them AVAILABLE again. */
    PAYMENT_DECLINED,
    /** Seats were HELD (cancelled while pending) or SOLD (cancelled after confirm): AVAILABLE again. */
    CUSTOMER_CANCELLED,
    /** Catalog rejected the hold, nothing was held: Catalog does nothing. */
    SEATS_REJECTED;

    /** True when Catalog has seats to give back for this reason. */
    public boolean releasesSeats() {
        return this != SEATS_REJECTED;
    }
}
