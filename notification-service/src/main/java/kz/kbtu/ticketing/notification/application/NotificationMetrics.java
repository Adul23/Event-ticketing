package kz.kbtu.ticketing.notification.application;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import kz.kbtu.ticketing.notification.domain.NotificationType;
import org.springframework.stereotype.Component;

import java.util.EnumMap;
import java.util.Map;

@Component
public class NotificationMetrics {

    private final Map<NotificationType, Counter> sent = new EnumMap<>(NotificationType.class);
    private final Map<NotificationType, Counter> failed = new EnumMap<>(NotificationType.class);

    public NotificationMetrics(MeterRegistry registry) {
        for (NotificationType type : NotificationType.values()) {
            sent.put(type, Counter.builder("notifications.sent")
                    .description("Notifications delivered")
                    .tag("type", type.name())
                    .register(registry));
            failed.put(type, Counter.builder("notifications.failed")
                    .description("Notifications that failed after all attempts")
                    .tag("type", type.name())
                    .register(registry));
        }
    }

    public void sent(NotificationType type) {
        sent.get(type).increment();
    }

    public void failed(NotificationType type) {
        failed.get(type).increment();
    }
}
