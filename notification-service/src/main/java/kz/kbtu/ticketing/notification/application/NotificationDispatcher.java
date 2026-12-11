package kz.kbtu.ticketing.notification.application;

import kz.kbtu.ticketing.notification.config.NotificationProperties;
import kz.kbtu.ticketing.notification.domain.Notification;
import kz.kbtu.ticketing.notification.persistence.NotificationRepository;
import org.springframework.data.domain.Limit;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.util.List;

@Component
public class NotificationDispatcher {

    private final NotificationRepository notifications;
    private final DeliveryAttempts attempts;
    private final NotificationProperties properties;
    private final Clock clock;

    public NotificationDispatcher(NotificationRepository notifications, DeliveryAttempts attempts,
                                  NotificationProperties properties, Clock clock) {
        this.notifications = notifications;
        this.attempts = attempts;
        this.properties = properties;
        this.clock = clock;
    }

    @Scheduled(fixedDelayString = "${app.notification.dispatch-interval-ms:5000}",
            initialDelayString = "${app.notification.dispatch-interval-ms:5000}")
    @Transactional
    public void dispatchDue() {
        List<Notification> due = notifications.findDue(clock.instant(), Limit.of(properties.dispatchBatchSize()));
        due.forEach(attempts::attempt);
    }
}
