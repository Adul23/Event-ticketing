package kz.kbtu.ticketing.catalog.application;

import kz.kbtu.ticketing.catalog.domain.Event;
import kz.kbtu.ticketing.catalog.domain.Seat;
import kz.kbtu.ticketing.catalog.domain.SeatStatus;
import kz.kbtu.ticketing.catalog.persistence.EventRepository;
import kz.kbtu.ticketing.catalog.persistence.OutboxStore;
import kz.kbtu.ticketing.catalog.persistence.ProcessedEventStore;
import kz.kbtu.ticketing.catalog.persistence.SeatRepository;
import kz.kbtu.ticketing.common.events.BookingCancelled;
import kz.kbtu.ticketing.common.events.BookingConfirmed;
import kz.kbtu.ticketing.common.events.BookingRequested;
import kz.kbtu.ticketing.common.events.RejectionReason;
import kz.kbtu.ticketing.common.events.SeatsHeld;
import kz.kbtu.ticketing.common.events.SeatsRejected;
import kz.kbtu.ticketing.common.events.Topics;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.util.List;
import java.util.Optional;

/**
 * The catalog side of the booking saga. Each method is ONE transaction: the processed_events row,
 * the seat changes and the outbox row commit together or not at all. If anything fails, Kafka
 * redelivers and the whole step runs again.
 */
@Service
public class SeatInventoryService {

    private static final Logger log = LoggerFactory.getLogger(SeatInventoryService.class);

    private final EventRepository events;
    private final SeatRepository seats;
    private final ProcessedEventStore processedEvents;
    private final OutboxStore outbox;
    private final Clock clock;

    public SeatInventoryService(EventRepository events, SeatRepository seats, ProcessedEventStore processedEvents,
                                OutboxStore outbox, Clock clock) {
        this.events = events;
        this.seats = seats;
        this.processedEvents = processedEvents;
        this.outbox = outbox;
        this.clock = clock;
    }

    /** Hold all requested seats or none, then answer on seats.events. */
    @Transactional
    public void onBookingRequested(BookingRequested message) {
        if (!processedEvents.markProcessed(message.messageId(), "BookingRequested")) {
            log.info("Duplicate BookingRequested {} ignored", message.messageId());
            return;
        }
        List<Long> seatIds = message.seatIds().stream().distinct().sorted().toList();
        Optional<RejectionReason> rejection = tryHold(message, seatIds);

        if (rejection.isPresent()) {
            log.info("Booking {}: seats {} rejected ({})", message.bookingId(), seatIds, rejection.get());
            outbox.add(Topics.SEATS, SeatsRejected.of(message.bookingId(), rejection.get()));
        } else {
            log.info("Booking {}: seats {} held", message.bookingId(), seatIds);
            outbox.add(Topics.SEATS, SeatsHeld.of(message.bookingId(), seatIds));
        }
    }

    /** Payment captured: HELD -> SOLD. */
    @Transactional
    public void onBookingConfirmed(BookingConfirmed message) {
        if (!processedEvents.markProcessed(message.messageId(), "BookingConfirmed")) {
            log.info("Duplicate BookingConfirmed {} ignored", message.messageId());
            return;
        }
        List<Seat> held = seats.lockAllByBookingId(message.bookingId()).stream()
                .filter(seat -> seat.getStatus() == SeatStatus.HELD)
                .toList();
        if (held.isEmpty()) {
            log.warn("BookingConfirmed for booking {}: no HELD seats, nothing to sell", message.bookingId());
            return;
        }
        held.forEach(seat -> seat.sell(message.bookingId()));
        log.info("Booking {}: seats {} sold", message.bookingId(), held.stream().map(Seat::getId).toList());
    }

    /**
     * PAYMENT_DECLINED / CUSTOMER_CANCELLED: HELD or SOLD -> AVAILABLE.
     * SEATS_REJECTED: nothing, the seats were never held for this booking.
     * Seats are found by bookingId, so a seat that another booking holds now is never touched.
     */
    @Transactional
    public void onBookingCancelled(BookingCancelled message) {
        if (!processedEvents.markProcessed(message.messageId(), "BookingCancelled")) {
            log.info("Duplicate BookingCancelled {} ignored", message.messageId());
            return;
        }
        if (!message.reason().releasesSeats()) {
            log.debug("Booking {} cancelled with {}: no seats to release", message.bookingId(), message.reason());
            return;
        }
        List<Seat> taken = seats.lockAllByBookingId(message.bookingId());
        taken.forEach(seat -> seat.release(message.bookingId()));
        log.info("Booking {} cancelled ({}): seats {} released", message.bookingId(), message.reason(),
                taken.stream().map(Seat::getId).toList());
    }

    private Optional<RejectionReason> tryHold(BookingRequested message, List<Long> seatIds) {
        if (message.eventId() == null || seatIds.isEmpty()) {
            return Optional.of(RejectionReason.NOT_FOUND);
        }
        Optional<Event> event = events.findById(message.eventId());
        if (event.isEmpty()) {
            return Optional.of(RejectionReason.NOT_FOUND);
        }
        List<Seat> locked = seats.lockAllById(seatIds);   // FOR UPDATE: no other booking can take them now
        if (locked.size() != seatIds.size() || locked.stream().anyMatch(seat -> !seat.belongsTo(message.eventId()))) {
            return Optional.of(RejectionReason.NOT_FOUND);
        }
        if (!event.get().isOnSale(clock.instant())
                || locked.stream().anyMatch(seat -> !seat.isAvailableFor(message.bookingId()))) {
            return Optional.of(RejectionReason.NOT_AVAILABLE);
        }
        locked.forEach(seat -> seat.hold(message.bookingId()));
        return Optional.empty();
    }
}
