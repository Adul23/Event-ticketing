package kz.kbtu.ticketing.booking.web.dto;

import java.math.BigDecimal;

public record BookingItemResponse(Long seatId, String seatLabel, BigDecimal price) {
}
