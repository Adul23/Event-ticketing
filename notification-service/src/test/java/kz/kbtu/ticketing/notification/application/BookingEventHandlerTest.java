package kz.kbtu.ticketing.notification.application;

import kz.kbtu.ticketing.common.events.BookingCancelled;
import kz.kbtu.ticketing.common.events.BookingConfirmed;
import kz.kbtu.ticketing.common.events.CancellationReason;
import kz.kbtu.ticketing.notification.config.NotificationProperties;
import kz.kbtu.ticketing.notification.domain.Notification;
import kz.kbtu.ticketing.notification.domain.NotificationStatus;
import kz.kbtu.ticketing.notification.domain.NotificationType;
import kz.kbtu.ticketing.notification.persistence.NotificationRepository;
import kz.kbtu.ticketing.notification.persistence.ProcessedEventStore;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;

@ExtendWith(MockitoExtension.class)
class BookingEventHandlerTest {

    private static final Instant NOW = Instant.parse("2026-12-10T10:00:00Z");
    private static final UUID BOOKING = UUID.fromString("6f1c2a7e-0000-4000-8000-000000000001");

    @Mock
    NotificationRepository notifications;
    @Mock
    ProcessedEventStore processedEvents;

    BookingEventHandler handler;

    @BeforeEach
    void setUp() {
        var properties = new NotificationProperties("log", Duration.ofSeconds(30), 50, ZoneId.of("Asia/Almaty"),
                "no-reply@ticketing.local");
        handler = new BookingEventHandler(notifications, processedEvents, new NotificationTexts(properties),
                Clock.fixed(NOW, ZoneOffset.UTC));
    }

    private static BookingConfirmed confirmed(Instant startsAt) {
        return new BookingConfirmed(UUID.randomUUID(), BOOKING, "buyer-1", "buyer@demo.test",
                1L, "Rock Night", startsAt, List.of(1L, 2L), new BigDecimal("30000.00"), "KZT", NOW, 1);
    }

    private static BookingCancelled cancelled(CancellationReason reason) {
        return new BookingCancelled(UUID.randomUUID(), BOOKING, "buyer-1", "buyer@demo.test",
                1L, "Rock Night", NOW.plus(Duration.ofDays(10)), List.of(1L, 2L), new BigDecimal("30000.00"), "KZT",
                reason, NOW, 1);
    }

    @Test
    void confirmedCreatesConfirmationAndReminder() {
        given(processedEvents.markProcessed(any(), eq("BookingConfirmed"))).willReturn(true);

        handler.onConfirmed(confirmed(NOW.plus(Duration.ofDays(10))));

        ArgumentCaptor<Notification> saved = ArgumentCaptor.forClass(Notification.class);
        then(notifications).should(times(2)).save(saved.capture());
        assertThat(saved.getAllValues()).extracting(Notification::getType)
                .containsExactly(NotificationType.BOOKING_CONFIRMED, NotificationType.REMINDER);
        assertThat(saved.getAllValues().getFirst().getBody())
                .contains("Rock Night", "1, 2", "30000.00 KZT");
    }

    @Test
    void confirmedLessThan24HoursBeforeStartHasNoReminder() {
        given(processedEvents.markProcessed(any(), any())).willReturn(true);

        handler.onConfirmed(confirmed(NOW.plus(Duration.ofHours(5))));

        ArgumentCaptor<Notification> saved = ArgumentCaptor.forClass(Notification.class);
        then(notifications).should(times(1)).save(saved.capture());
        assertThat(saved.getValue().getType()).isEqualTo(NotificationType.BOOKING_CONFIRMED);
    }

    @Test
    void duplicateMessageIsSkipped() {
        given(processedEvents.markProcessed(any(), any())).willReturn(false);

        handler.onConfirmed(confirmed(NOW.plus(Duration.ofDays(10))));

        then(notifications).should(never()).save(any());
    }

    @Test
    void cancelledCancelsThePendingReminderAndTellsTheBuyer() {
        Notification reminder = Notification.reminder("buyer-1", null, BOOKING, "Reminder", "Soon",
                NOW.plus(Duration.ofDays(10)), NOW).orElseThrow();
        given(processedEvents.markProcessed(any(), eq("BookingCancelled"))).willReturn(true);
        given(notifications.findByBookingIdAndType(BOOKING, NotificationType.REMINDER)).willReturn(Optional.of(reminder));

        handler.onCancelled(cancelled(CancellationReason.PAYMENT_DECLINED));

        assertThat(reminder.getStatus()).isEqualTo(NotificationStatus.CANCELLED);
        ArgumentCaptor<Notification> saved = ArgumentCaptor.forClass(Notification.class);
        then(notifications).should().save(saved.capture());
        assertThat(saved.getValue().getType()).isEqualTo(NotificationType.BOOKING_CANCELLED);
        assertThat(saved.getValue().getBody()).contains("payment was declined");
    }

    @Test
    void eventWithoutBuyerIsInvalidAndNotRetried() {
        var broken = new BookingConfirmed(UUID.randomUUID(), BOOKING, null, null,
                1L, "Rock Night", NOW, List.of(), null, null, NOW, 1);

        assertThatThrownBy(() -> handler.onConfirmed(broken)).isInstanceOf(InvalidEventException.class);
        then(processedEvents).shouldHaveNoInteractions();
    }

    @Test
    void unknownReasonIsShownAsText() {
        assertThat(NotificationTexts.reason("VENUE_CLOSED")).isEqualTo("venue closed");
        assertThat(NotificationTexts.reason(null)).isEqualTo("no reason given");
    }
}
