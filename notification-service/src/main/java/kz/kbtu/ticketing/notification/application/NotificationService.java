package kz.kbtu.ticketing.notification.application;

import kz.kbtu.ticketing.notification.domain.Notification;
import kz.kbtu.ticketing.notification.domain.NotificationStatus;
import kz.kbtu.ticketing.notification.domain.NotificationType;
import kz.kbtu.ticketing.notification.persistence.NotificationRepository;
import kz.kbtu.ticketing.notification.persistence.NotificationSpecs;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.util.EnumMap;
import java.util.Map;
import java.util.UUID;

@Service
@Transactional(readOnly = true)
public class NotificationService {

    private final NotificationRepository notifications;
    private final DeliveryAttempts attempts;
    private final Clock clock;

    public NotificationService(NotificationRepository notifications, DeliveryAttempts attempts, Clock clock) {
        this.notifications = notifications;
        this.attempts = attempts;
        this.clock = clock;
    }

    public Page<Notification> search(String recipientId, NotificationType type, NotificationStatus status,
                                     UUID bookingId, Pageable pageable) {
        return notifications.findAll(NotificationSpecs.search(recipientId, type, status, bookingId), pageable);
    }

    public Notification get(UUID id) {
        return notifications.findWithDeliveriesById(id).orElseThrow(() -> new NotificationNotFoundException(id));
    }

    @Transactional
    public Notification markRead(UUID id) {
        Notification notification = get(id);
        notification.markRead(clock.instant());
        return notification;
    }

    @Transactional
    public Notification retry(UUID id) {
        Notification notification = get(id);
        notification.reopenForManualRetry(clock.instant());
        attempts.attempt(notification);
        return notification;
    }

    public Stats stats() {
        Map<NotificationStatus, Long> byStatus = new EnumMap<>(NotificationStatus.class);
        Map<NotificationType, Long> byType = new EnumMap<>(NotificationType.class);
        for (NotificationStatus s : NotificationStatus.values()) {
            byStatus.put(s, 0L);
        }
        for (NotificationType t : NotificationType.values()) {
            byType.put(t, 0L);
        }
        long total = 0;
        for (NotificationRepository.StatsRow row : notifications.countByStatusAndType()) {
            byStatus.merge(row.getStatus(), row.getTotal(), Long::sum);
            byType.merge(row.getType(), row.getTotal(), Long::sum);
            total += row.getTotal();
        }
        return new Stats(total, byStatus, byType);
    }

    public record Stats(long total, Map<NotificationStatus, Long> byStatus, Map<NotificationType, Long> byType) {
    }
}
