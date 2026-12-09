package kz.kbtu.ticketing.booking.domain;

import java.util.Objects;

/** One seat in a booking. Label and price are copied from Catalog when the booking is made. */
public record BookingItem(Long seatId, String seatLabel, Money price) {

    public BookingItem {
        Objects.requireNonNull(seatId, "seatId");
        Objects.requireNonNull(seatLabel, "seatLabel");
        Objects.requireNonNull(price, "price");
    }
}
