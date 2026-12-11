package kz.kbtu.ticketing.notification.web.dto;

import kz.kbtu.ticketing.notification.domain.NotificationStatus;
import kz.kbtu.ticketing.notification.domain.NotificationType;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record NotificationDetailsResponse(UUID id, String recipientId, UUID bookingId, NotificationType type,
                                          NotificationStatus status, String subject, String body,
                                          Instant scheduledAt, Instant sentAt, Instant readAt, Instant createdAt,
                                          int attempts, List<DeliveryResponse> deliveries) {
}
