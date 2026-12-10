package kz.kbtu.ticketing.booking.application;

import kz.kbtu.ticketing.booking.domain.Money;

import java.time.Instant;
import java.util.List;

/** The part of Catalog's event that Booking needs. Exact JSON shape: to agree with C. */
public record CatalogEvent(Long id, Instant startsAt, boolean onSale, List<Seat> seats) {

    public record Seat(Long id, String label, Money price) {
    }
}
