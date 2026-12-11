package kz.kbtu.ticketing.catalog.web.dto;

import java.time.Instant;
import java.util.List;

/**
 * GET /api/v1/events/{id}. This is also the contract of booking-service's CatalogClient,
 * which reads id, title, startsAt, onSale and seats[].id / label / price; the other fields are extra.
 */
public record EventDetailsResponse(Long id, String title, String description, String venue, Instant startsAt,
                                   String status, boolean onSale, String currency, String organizerId,
                                   List<SeatResponse> seats) {
}
