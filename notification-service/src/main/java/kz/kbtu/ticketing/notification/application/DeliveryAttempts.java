package kz.kbtu.ticketing.notification.application;

import kz.kbtu.ticketing.notification.config.NotificationProperties;
import kz.kbtu.ticketing.notification.domain.Notification;
import kz.kbtu.ticketing.notification.domain.NotificationStatus;
import kz.kbtu.ticketing.notification.sender.NotificationSender;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Instant;

@Component
public class DeliveryAttempts {

    private static final Logger log = LoggerFactory.getLogger(DeliveryAttempts.class);

    private final NotificationSender sender;
    private final NotificationMetrics metrics;
    private final NotificationProperties properties;
    private final Clock clock;

    public DeliveryAttempts(NotificationSender sender, NotificationMetrics metrics,
                            NotificationProperties properties, Clock clock) {
        this.sender = sender;
        this.metrics = metrics;
        this.properties = properties;
        this.clock = clock;
    }

    public void attempt(Notification notification) {
        Instant now = clock.instant();
        try {
            sender.send(notification);
        } catch (RuntimeException e) {
            notification.recordFailure(sender.channel(), e.getMessage(), properties.retryDelay(), now);
            if (notification.getStatus() == NotificationStatus.FAILED) {
                metrics.failed(notification.getType());
                log.warn("Notification {} FAILED after {} attempts: {}",
                        notification.getId(), notification.attempts(), e.getMessage());
            } else {
                log.info("Notification {} attempt {} failed, next try at {}: {}", notification.getId(),
                        notification.attempts(), notification.getScheduledAt(), e.getMessage());
            }
            return;
        }
        notification.recordSuccess(sender.channel(), now);
        metrics.sent(notification.getType());
    }
}
