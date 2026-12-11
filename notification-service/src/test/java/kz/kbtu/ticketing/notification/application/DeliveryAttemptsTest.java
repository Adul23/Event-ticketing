package kz.kbtu.ticketing.notification.application;

import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import kz.kbtu.ticketing.notification.config.NotificationProperties;
import kz.kbtu.ticketing.notification.domain.Notification;
import kz.kbtu.ticketing.notification.domain.NotificationStatus;
import kz.kbtu.ticketing.notification.domain.NotificationType;
import kz.kbtu.ticketing.notification.sender.LogNotificationSender;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class DeliveryAttemptsTest {

    private static final Instant NOW = Instant.parse("2026-12-10T10:00:00Z");

    private final SimpleMeterRegistry registry = new SimpleMeterRegistry();
    private final DeliveryAttempts attempts = new DeliveryAttempts(new LogNotificationSender(),
            new NotificationMetrics(registry),
            new NotificationProperties("log", Duration.ofSeconds(30), 50, ZoneId.of("UTC"), "no-reply@test"),
            Clock.fixed(NOW, ZoneOffset.UTC));

    private static Notification to(String email) {
        return Notification.immediate(NotificationType.BOOKING_CONFIRMED, "buyer-1", email, UUID.randomUUID(),
                "Confirmed", "Body", NOW);
    }

    private double counter(String name) {
        return registry.get(name).tag("type", "BOOKING_CONFIRMED").counter().count();
    }

    @Test
    void successIsSentAndCounted() {
        Notification n = to("buyer@demo.test");

        attempts.attempt(n);

        assertThat(n.getStatus()).isEqualTo(NotificationStatus.SENT);
        assertThat(n.getDeliveries().getFirst().getChannel()).isEqualTo("LOG");
        assertThat(counter("notifications.sent")).isEqualTo(1.0);
    }

    @Test
    void failingRecipientEndsFailedAfterThreeAttemptsAndIsCountedOnce() {
        Notification n = to("buyer@fail.test");

        attempts.attempt(n);
        attempts.attempt(n);
        assertThat(counter("notifications.failed")).isZero();
        attempts.attempt(n);

        assertThat(n.getStatus()).isEqualTo(NotificationStatus.FAILED);
        assertThat(n.attempts()).isEqualTo(3);
        assertThat(counter("notifications.failed")).isEqualTo(1.0);
        assertThat(counter("notifications.sent")).isZero();
    }
}
