package kz.kbtu.ticketing.catalog.domain;

/** AVAILABLE -> HELD (BookingRequested) -> SOLD (BookingConfirmed); HELD/SOLD -> AVAILABLE (BookingCancelled). */
public enum SeatStatus {
    AVAILABLE,
    HELD,
    SOLD
}
