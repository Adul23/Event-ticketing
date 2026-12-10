package kz.kbtu.ticketing.booking.web.dto;

import kz.kbtu.ticketing.booking.domain.PaymentStatus;

import java.math.BigDecimal;
import java.util.UUID;

/** GET /bookings/{id}/payment. Only the masked card; the fingerprint never leaves the service. */
public record PaymentResponse(UUID bookingId, PaymentStatus status, String card,
                              BigDecimal amount, String currency, String reference) {
}
