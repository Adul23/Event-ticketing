package kz.kbtu.ticketing.booking.events;

/** Why a booking was cancelled, so Catalog knows what happened to the seats. */
public enum CancellationReason {
    PAYMENT_DECLINED,   // seats were HELD
    CUSTOMER_CANCELLED, // seats were HELD (cancelled while pending) or SOLD (cancelled after confirm)
    SEATS_REJECTED      // nothing was held
}
