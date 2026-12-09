package kz.kbtu.ticketing.booking.web.dto;

import kz.kbtu.ticketing.booking.domain.BookingStatus;
import kz.kbtu.ticketing.booking.domain.StatusReason;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record BookingResponse(UUID id, String buyerId, Long eventId, Instant eventStartsAt,
                              BookingStatus status, StatusReason statusReason,
                              BigDecimal totalAmount, String currency,
                              List<BookingItemResponse> items, Instant createdAt) {
}
