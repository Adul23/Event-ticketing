package kz.kbtu.ticketing.notification.web.dto;

import kz.kbtu.ticketing.notification.domain.DeliveryOutcome;

import java.time.Instant;

public record DeliveryResponse(int attemptNo, String channel, DeliveryOutcome outcome, String error,
                               Instant attemptedAt) {
}
