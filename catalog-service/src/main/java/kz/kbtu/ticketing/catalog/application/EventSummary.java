package kz.kbtu.ticketing.catalog.application;

import kz.kbtu.ticketing.catalog.domain.Event;

import java.math.BigDecimal;

/** One row of the event list: the event plus how many seats are still free and from which price. */
public record EventSummary(Event event, long availableSeats, BigDecimal minPrice) {
}
