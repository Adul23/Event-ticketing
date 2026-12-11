package kz.kbtu.ticketing.notification.security;

import kz.kbtu.ticketing.notification.persistence.NotificationRepository;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Component;

import java.util.UUID;

@Component("notificationGuard")
public class NotificationGuard {

    private final NotificationRepository notifications;

    public NotificationGuard(NotificationRepository notifications) {
        this.notifications = notifications;
    }

    public boolean isOwner(UUID notificationId, Authentication authentication) {
        return notifications.findById(notificationId)
                .map(n -> n.isOwnedBy(authentication.getName()))
                .orElse(true);
    }
}
