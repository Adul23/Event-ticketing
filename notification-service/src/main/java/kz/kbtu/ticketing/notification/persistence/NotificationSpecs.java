package kz.kbtu.ticketing.notification.persistence;

import kz.kbtu.ticketing.notification.domain.Notification;
import kz.kbtu.ticketing.notification.domain.NotificationStatus;
import kz.kbtu.ticketing.notification.domain.NotificationType;
import org.springframework.data.jpa.domain.Specification;

import java.util.UUID;

public final class NotificationSpecs {

    private NotificationSpecs() {
    }

    public static Specification<Notification> search(String recipientId, NotificationType type,
                                                     NotificationStatus status, UUID bookingId) {
        return Specification.allOf(
                equal("recipientId", recipientId),
                equal("type", type),
                equal("status", status),
                equal("bookingId", bookingId));
    }

    private static Specification<Notification> equal(String attribute, Object value) {
        return (root, query, cb) -> value == null ? null : cb.equal(root.get(attribute), value);
    }
}
