package kz.kbtu.ticketing.notification.application;

import kz.kbtu.ticketing.notification.domain.Notification;
import kz.kbtu.ticketing.notification.domain.NotificationType;
import kz.kbtu.ticketing.notification.events.BookingCancelled;
import kz.kbtu.ticketing.notification.events.BookingConfirmed;
import kz.kbtu.ticketing.notification.persistence.NotificationRepository;
import kz.kbtu.ticketing.notification.persistence.ProcessedEventStore;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.UUID;

@Service
public class BookingEventHandler {

    private static final Logger log = LoggerFactory.getLogger(BookingEventHandler.class);

    private final NotificationRepository notifications;
    private final ProcessedEventStore processedEvents;
    private final NotificationTexts texts;
    private final Clock clock;

    public BookingEventHandler(NotificationRepository notifications, ProcessedEventStore processedEvents,
                               NotificationTexts texts, Clock clock) {
        this.notifications = notifications;
        this.processedEvents = processedEvents;
        this.texts = texts;
        this.clock = clock;
    }

    @Transactional
    public void onConfirmed(BookingConfirmed e) {
        requireValid(e.messageId(), e.bookingId(), e.buyerId(), "BookingConfirmed");
        if (!processedEvents.markProcessed(e.messageId(), "BookingConfirmed")) {
            log.info("Duplicate BookingConfirmed {} for booking {}, skipped", e.messageId(), e.bookingId());
            return;
        }
        Instant now = clock.instant();

        if (!notifications.existsByBookingIdAndType(e.bookingId(), NotificationType.BOOKING_CONFIRMED)) {
            notifications.save(Notification.immediate(NotificationType.BOOKING_CONFIRMED,
                    e.buyerId(), e.buyerEmail(), e.bookingId(),
                    texts.confirmedSubject(e), texts.confirmedBody(e), now));
        }

        if (e.startsAt() != null && !notifications.existsByBookingIdAndType(e.bookingId(), NotificationType.REMINDER)) {
            Notification.reminder(e.buyerId(), e.buyerEmail(), e.bookingId(),
                            texts.reminderSubject(e), texts.reminderBody(e), e.startsAt(), now)
                    .ifPresentOrElse(notifications::save,
                            () -> log.info("Booking {} starts in less than 24 h, no reminder", e.bookingId()));
        }
        log.info("Booking {} confirmed, notifications stored", e.bookingId());
    }

    @Transactional
    public void onCancelled(BookingCancelled e) {
        requireValid(e.messageId(), e.bookingId(), e.buyerId(), "BookingCancelled");
        if (!processedEvents.markProcessed(e.messageId(), "BookingCancelled")) {
            log.info("Duplicate BookingCancelled {} for booking {}, skipped", e.messageId(), e.bookingId());
            return;
        }

        notifications.findByBookingIdAndType(e.bookingId(), NotificationType.REMINDER)
                .ifPresent(Notification::cancelReminder);

        if (!notifications.existsByBookingIdAndType(e.bookingId(), NotificationType.BOOKING_CANCELLED)) {
            notifications.save(Notification.immediate(NotificationType.BOOKING_CANCELLED,
                    e.buyerId(), e.buyerEmail(), e.bookingId(),
                    texts.cancelledSubject(e), texts.cancelledBody(e), clock.instant()));
        }
        log.info("Booking {} cancelled ({}), notifications updated", e.bookingId(), e.reason());
    }

    private static void requireValid(UUID messageId, UUID bookingId, String buyerId, String type) {
        if (messageId == null || bookingId == null || buyerId == null || buyerId.isBlank()) {
            throw new InvalidEventException(type + " without messageId, bookingId or buyerId");
        }
    }
}
