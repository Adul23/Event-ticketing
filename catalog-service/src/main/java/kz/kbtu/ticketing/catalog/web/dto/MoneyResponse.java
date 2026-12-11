package kz.kbtu.ticketing.catalog.web.dto;

import java.math.BigDecimal;

/** {"amount": 15000.00, "currency": "KZT"}: the same shape as booking-service's Money. */
public record MoneyResponse(BigDecimal amount, String currency) {
}
