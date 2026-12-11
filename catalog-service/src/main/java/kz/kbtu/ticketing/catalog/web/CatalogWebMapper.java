package kz.kbtu.ticketing.catalog.web;

import kz.kbtu.ticketing.catalog.application.EventSummary;
import kz.kbtu.ticketing.catalog.application.NewEvent;
import kz.kbtu.ticketing.catalog.domain.Event;
import kz.kbtu.ticketing.catalog.domain.Seat;
import kz.kbtu.ticketing.catalog.web.dto.CreateEventRequest;
import kz.kbtu.ticketing.catalog.web.dto.EventDetailsResponse;
import kz.kbtu.ticketing.catalog.web.dto.EventSummaryResponse;
import kz.kbtu.ticketing.catalog.web.dto.MoneyResponse;
import kz.kbtu.ticketing.catalog.web.dto.SeatResponse;

import java.time.Clock;
import java.time.Instant;

/** Entities never leave the web layer as JSON: only these DTOs do. */
final class CatalogWebMapper {

    private CatalogWebMapper() {
    }

    static NewEvent toCommand(CreateEventRequest request) {
        return new NewEvent(request.title().trim(), request.description(), request.venue().trim(),
                request.startsAt(), request.currency(),
                request.seats().stream().map(s -> new Event.NewSeat(s.label().trim(), s.price())).toList());
    }

    static EventDetailsResponse toDetails(Event event, Clock clock) {
        return new EventDetailsResponse(event.getId(), event.getTitle(), event.getDescription(), event.getVenue(),
                event.getStartsAt(), event.getStatus().name(), event.isOnSale(clock.instant()), event.getCurrency(),
                event.getOrganizerId(),
                event.getSeats().stream().map(seat -> toSeat(seat, event.getCurrency())).toList());
    }

    static EventSummaryResponse toSummary(EventSummary summary, Instant now) {
        Event event = summary.event();
        MoneyResponse minPrice = summary.minPrice() == null ? null
                : new MoneyResponse(summary.minPrice(), event.getCurrency());
        return new EventSummaryResponse(event.getId(), event.getTitle(), event.getVenue(), event.getStartsAt(),
                event.getStatus().name(), event.isOnSale(now), summary.availableSeats(), minPrice);
    }

    private static SeatResponse toSeat(Seat seat, String currency) {
        return new SeatResponse(seat.getId(), seat.getLabel(), new MoneyResponse(seat.getPrice(), currency),
                seat.getStatus().name());
    }
}
