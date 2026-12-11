package kz.kbtu.ticketing.catalog.web.dto;

import java.time.Instant;

/** One row of GET /api/v1/events. minPrice is null when no seat is free. */
public record EventSummaryResponse(Long id, String title, String venue, Instant startsAt, String status,
                                   boolean onSale, long availableSeats, MoneyResponse minPrice) {
}
