package kz.kbtu.ticketing.booking.catalog;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

/**
 * The JSON of catalog's GET /api/v1/events/{id} (contract in catalog-service/README.md).
 * Only the fields booking needs; the rest is ignored.
 */
public record CatalogEventResponse(Long id, Instant startsAt, boolean onSale,
                                   String currency, List<Seat> seats) {

    public record Seat(Long id, String label, Price price) {
    }

    public record Price(BigDecimal amount, String currency) {
    }
}
