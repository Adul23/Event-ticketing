package kz.kbtu.ticketing.catalog.web.dto;

/** status: AVAILABLE | HELD | SOLD. Who holds a seat is never shown. */
public record SeatResponse(Long id, String label, MoneyResponse price, String status) {
}
