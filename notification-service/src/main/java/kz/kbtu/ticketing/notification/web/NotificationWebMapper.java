package kz.kbtu.ticketing.notification.web;

import kz.kbtu.ticketing.notification.domain.Delivery;
import kz.kbtu.ticketing.notification.domain.Notification;
import kz.kbtu.ticketing.notification.web.dto.DeliveryResponse;
import kz.kbtu.ticketing.notification.web.dto.NotificationDetailsResponse;
import kz.kbtu.ticketing.notification.web.dto.NotificationResponse;
import org.springframework.stereotype.Component;

@Component
public class NotificationWebMapper {

    public NotificationResponse toResponse(Notification n) {
        return new NotificationResponse(n.getId(), n.getRecipientId(), n.getBookingId(), n.getType(), n.getStatus(),
                n.getSubject(), n.getBody(), n.getScheduledAt(), n.getSentAt(), n.getReadAt(), n.getCreatedAt());
    }

    public NotificationDetailsResponse toDetails(Notification n) {
        return new NotificationDetailsResponse(n.getId(), n.getRecipientId(), n.getBookingId(), n.getType(),
                n.getStatus(), n.getSubject(), n.getBody(), n.getScheduledAt(), n.getSentAt(), n.getReadAt(),
                n.getCreatedAt(), n.attempts(),
                n.getDeliveries().stream().map(NotificationWebMapper::toDelivery).toList());
    }

    private static DeliveryResponse toDelivery(Delivery d) {
        return new DeliveryResponse(d.getAttemptNo(), d.getChannel(), d.getOutcome(), d.getError(), d.getAttemptedAt());
    }
}
