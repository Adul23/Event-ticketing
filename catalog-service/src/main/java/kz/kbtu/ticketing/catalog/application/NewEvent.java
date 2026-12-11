package kz.kbtu.ticketing.catalog.application;

import kz.kbtu.ticketing.catalog.domain.Event;

import java.time.Instant;
import java.util.List;

/** Input of EventService.create, already validated by the web layer. */
public record NewEvent(String title, String description, String venue, Instant startsAt, String currency,
                       List<Event.NewSeat> seats) {
}
