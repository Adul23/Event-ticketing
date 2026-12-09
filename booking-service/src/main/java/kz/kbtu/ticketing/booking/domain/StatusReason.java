package kz.kbtu.ticketing.booking.domain;

/** Why a booking ended as REJECTED or CANCELLED. Also sent as "reason" in BookingCancelled. */
public enum StatusReason {
    SEATS_REJECTED,
    PAYMENT_DECLINED,
    CUSTOMER_CANCELLED
}
