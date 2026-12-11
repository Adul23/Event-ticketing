package kz.kbtu.ticketing.notification.domain;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class NotificationTest {

    private static final Instant NOW = Instant.parse("2026-12-10T10:00:00Z");
    private static final Duration RETRY_DELAY = Duration.ofSeconds(30);
    private static final UUID BOOKING = UUID.fromString("6f1c2a7e-0000-4000-8000-000000000001");

    private static Notification confirmed() {
        return Notification.immediate(NotificationType.BOOKING_CONFIRMED, "buyer-1", "buyer@demo.test",
                BOOKING, "Confirmed", "Your tickets are confirmed", NOW);
    }

    private static Notification reminderFor(Instant startsAt) {
        return Notification.reminder("buyer-1", "buyer@demo.test", BOOKING, "Reminder", "Starts soon", startsAt, NOW)
                .orElseThrow();
    }

    @Test
    void newNotificationIsPendingAndDueImmediately() {
        Notification n = confirmed();

        assertThat(n.getStatus()).isEqualTo(NotificationStatus.PENDING);
        assertThat(n.isDue(NOW)).isTrue();
        assertThat(n.attempts()).isZero();
    }

    @Test
    void successfulAttemptMakesItSent() {
        Notification n = confirmed();

        n.recordSuccess("LOG", NOW);

        assertThat(n.getStatus()).isEqualTo(NotificationStatus.SENT);
        assertThat(n.getSentAt()).isEqualTo(NOW);
        assertThat(n.getDeliveries()).singleElement()
                .satisfies(d -> {
                    assertThat(d.getAttemptNo()).isEqualTo(1);
                    assertThat(d.getOutcome()).isEqualTo(DeliveryOutcome.SUCCESS);
                });
    }

    @Nested
    class AtMostThreeAttempts {

        @Test
        void failureBeforeTheLimitKeepsItPendingAndPushesTheNextTryBack() {
            Notification n = confirmed();

            n.recordFailure("LOG", "timeout", RETRY_DELAY, NOW);
            n.recordFailure("LOG", "timeout", RETRY_DELAY, NOW);

            assertThat(n.getStatus()).isEqualTo(NotificationStatus.PENDING);
            assertThat(n.attempts()).isEqualTo(2);
            assertThat(n.getScheduledAt()).isEqualTo(NOW.plusSeconds(60));
            assertThat(n.isDue(NOW)).isFalse();
        }

        @Test
        void thirdFailureMakesItFailed() {
            Notification n = confirmed();

            for (int i = 0; i < Notification.MAX_ATTEMPTS; i++) {
                n.recordFailure("LOG", "timeout", RETRY_DELAY, NOW);
            }

            assertThat(n.getStatus()).isEqualTo(NotificationStatus.FAILED);
            assertThat(n.attempts()).isEqualTo(3);
            assertThat(n.isDue(NOW.plus(Duration.ofDays(1)))).isFalse();
        }

        @Test
        void noFourthAutomaticAttempt() {
            Notification n = confirmed();
            for (int i = 0; i < Notification.MAX_ATTEMPTS; i++) {
                n.recordFailure("LOG", "timeout", RETRY_DELAY, NOW);
            }

            assertThatThrownBy(() -> n.recordFailure("LOG", "timeout", RETRY_DELAY, NOW))
                    .isInstanceOf(NotificationStateException.class);
            assertThatThrownBy(() -> n.recordSuccess("LOG", NOW))
                    .isInstanceOf(NotificationStateException.class);
        }

        @Test
        void manualRetryGivesExactlyOneMoreAttempt() {
            Notification n = confirmed();
            for (int i = 0; i < Notification.MAX_ATTEMPTS; i++) {
                n.recordFailure("LOG", "timeout", RETRY_DELAY, NOW);
            }

            n.reopenForManualRetry(NOW);
            assertThat(n.isDue(NOW)).isTrue();
            n.recordFailure("LOG", "still down", RETRY_DELAY, NOW);

            assertThat(n.getStatus()).isEqualTo(NotificationStatus.FAILED);
            assertThat(n.attempts()).isEqualTo(4);
        }

        @Test
        void onlyFailedCanBeRetried() {
            Notification n = confirmed();

            assertThatThrownBy(() -> n.reopenForManualRetry(NOW))
                    .isInstanceOf(NotificationStateException.class)
                    .hasMessageContaining("PENDING");
        }

        @Test
        void longErrorTextIsCut() {
            Notification n = confirmed();

            n.recordFailure("LOG", "x".repeat(2_000), RETRY_DELAY, NOW);

            assertThat(n.getDeliveries().getFirst().getError()).hasSize(Delivery.MAX_ERROR_LENGTH);
        }
    }

    @Nested
    class Reminders {

        @Test
        void reminderIsScheduled24HoursBeforeStart() {
            Instant startsAt = NOW.plus(Duration.ofDays(10));

            Notification reminder = reminderFor(startsAt);

            assertThat(reminder.getType()).isEqualTo(NotificationType.REMINDER);
            assertThat(reminder.getScheduledAt()).isEqualTo(startsAt.minus(Duration.ofHours(24)));
            assertThat(reminder.isDue(NOW)).isFalse();
        }

        @Test
        void noReminderWhenLessThan24HoursAreLeft() {
            Instant startsAt = NOW.plus(Duration.ofHours(23));

            assertThat(Notification.reminder("buyer-1", null, BOOKING, "Reminder", "Soon", startsAt, NOW)).isEmpty();
        }

        @Test
        void reminderOfCancelledBookingNeverGoesOut() {
            Notification reminder = reminderFor(NOW.plus(Duration.ofDays(10)));

            reminder.cancelReminder();

            assertThat(reminder.getStatus()).isEqualTo(NotificationStatus.CANCELLED);
            assertThat(reminder.isDue(NOW.plus(Duration.ofDays(30)))).isFalse();
            assertThatThrownBy(() -> reminder.recordSuccess("LOG", NOW))
                    .isInstanceOf(NotificationStateException.class);
        }

        @Test
        void cancellingIsIdempotentAndDoesNotTouchAnAlreadySentReminder() {
            Notification reminder = reminderFor(NOW.plus(Duration.ofDays(10)));
            reminder.recordSuccess("LOG", NOW);

            reminder.cancelReminder();
            reminder.cancelReminder();

            assertThat(reminder.getStatus()).isEqualTo(NotificationStatus.SENT);
        }

        @Test
        void onlyReminderCanBeCancelled() {
            assertThatThrownBy(() -> confirmed().cancelReminder())
                    .isInstanceOf(NotificationStateException.class);
        }

        @Test
        void immediateFactoryRefusesReminderType() {
            assertThatThrownBy(() -> Notification.immediate(NotificationType.REMINDER, "buyer-1", null, BOOKING,
                    "s", "b", NOW)).isInstanceOf(IllegalArgumentException.class);
        }
    }

    @Nested
    class Reading {

        @Test
        void sentNotificationCanBeMarkedReadOnce() {
            Notification n = confirmed();
            n.recordSuccess("LOG", NOW);

            n.markRead(NOW.plusSeconds(5));
            n.markRead(NOW.plusSeconds(99));

            assertThat(n.getReadAt()).isEqualTo(NOW.plusSeconds(5));
        }

        @Test
        void pendingNotificationCannotBeRead() {
            assertThatThrownBy(() -> confirmed().markRead(NOW))
                    .isInstanceOf(NotificationStateException.class);
        }

        @Test
        void ownerIsTheRecipient() {
            Notification n = confirmed();

            assertThat(n.isOwnedBy("buyer-1")).isTrue();
            assertThat(n.isOwnedBy("someone-else")).isFalse();
        }
    }

    @Test
    void blankRecipientIsRejected() {
        assertThatThrownBy(() -> Notification.immediate(NotificationType.BOOKING_CONFIRMED, " ", null, BOOKING,
                "s", "b", NOW)).isInstanceOf(IllegalArgumentException.class);
    }
}
