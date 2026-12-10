package kz.kbtu.ticketing.booking.application;

import kz.kbtu.ticketing.booking.domain.Booking;
import kz.kbtu.ticketing.booking.domain.BookingStatus;
import kz.kbtu.ticketing.booking.events.BookingCancelled;
import kz.kbtu.ticketing.booking.events.BookingConfirmed;
import kz.kbtu.ticketing.booking.events.CancellationReason;
import kz.kbtu.ticketing.booking.events.SeatsHeld;
import kz.kbtu.ticketing.booking.events.SeatsRejected;
import kz.kbtu.ticketing.booking.payment.CaptureResult;
import kz.kbtu.ticketing.booking.payment.PaymentProvider;
import kz.kbtu.ticketing.booking.persistence.BookingPersistenceAdapter;
import kz.kbtu.ticketing.booking.persistence.ProcessedEventStore;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

/**
 * Saga steps triggered by Kafka (seats.events). Runs on a consumer thread: there is no user here.
 * Each method is one transaction: the processed_events row, the booking change and the Spring
 * event commit together. If anything fails, all of it rolls back and Kafka redelivers; the
 * provider idempotency key (bookingId) makes the second capture harmless.
 */
@Service
public class BookingSagaService {

    private static final Logger log = LoggerFactory.getLogger(BookingSagaService.class);

    private final BookingPersistenceAdapter bookings;
    private final ProcessedEventStore processedEvents;
    private final PaymentProvider payments;
    private final ApplicationEventPublisher events;

    public BookingSagaService(BookingPersistenceAdapter bookings, ProcessedEventStore processedEvents,
                              PaymentProvider payments, ApplicationEventPublisher events) {
        this.bookings = bookings;
        this.processedEvents = processedEvents;
        this.payments = payments;
        this.events = events;
    }

    @Transactional
    public void onSeatsHeld(SeatsHeld event) {
        if (!processedEvents.markProcessed(event.eventId(), "SeatsHeld")) {
            log.info("Duplicate SeatsHeld {} ignored", event.eventId());
            return;
        }
        Booking booking = load(event.bookingId());
        if (booking.getStatus() != BookingStatus.PENDING) {
            // e.g. the customer cancelled while Catalog was holding the seats
            log.info("SeatsHeld for booking {} in status {} ignored", booking.getId(), booking.getStatus());
            return;
        }
        String reference = booking.getPayment().reference();
        CaptureResult result = payments.capture(reference, booking.getId().toString());

        if (result == CaptureResult.CAPTURED) {
            booking.confirm();
            bookings.save(booking);
            events.publishEvent(BookingConfirmed.of(booking.getId(), BookingService.seatIds(booking)));
        } else {
            payments.voidAuthorization(reference);
            booking.cancelAfterPaymentDeclined();
            bookings.save(booking);
            // compensation: Catalog releases the HELD seats
            events.publishEvent(BookingCancelled.of(booking.getId(), BookingService.seatIds(booking),
                    CancellationReason.PAYMENT_DECLINED));
        }
    }

    @Transactional
    public void onSeatsRejected(SeatsRejected event) {
        if (!processedEvents.markProcessed(event.eventId(), "SeatsRejected")) {
            log.info("Duplicate SeatsRejected {} ignored", event.eventId());
            return;
        }
        Booking booking = load(event.bookingId());
        if (booking.getStatus() != BookingStatus.PENDING) {
            log.info("SeatsRejected for booking {} in status {} ignored", booking.getId(), booking.getStatus());
            return;
        }
        payments.voidAuthorization(booking.getPayment().reference());
        booking.reject();
        bookings.save(booking);
        // nothing was held, so there is nothing for Catalog to compensate: no event
    }

    private Booking load(UUID bookingId) {
        return bookings.findById(bookingId).orElseThrow(() -> new BookingNotFoundException(bookingId));
    }
}
