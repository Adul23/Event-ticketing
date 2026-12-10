package kz.kbtu.ticketing.booking.application;

import kz.kbtu.ticketing.booking.domain.Booking;
import kz.kbtu.ticketing.booking.domain.BookingItem;
import kz.kbtu.ticketing.booking.domain.BookingRuleViolationException;
import kz.kbtu.ticketing.booking.domain.BookingStatus;
import kz.kbtu.ticketing.booking.domain.Money;
import kz.kbtu.ticketing.booking.domain.PaymentInfo;
import kz.kbtu.ticketing.booking.events.BookingCancelled;
import kz.kbtu.ticketing.booking.events.BookingRequested;
import kz.kbtu.ticketing.booking.events.CancellationReason;
import kz.kbtu.ticketing.booking.payment.CardFingerprinter;
import kz.kbtu.ticketing.booking.payment.CardNumbers;
import kz.kbtu.ticketing.booking.payment.PaymentProvider;
import kz.kbtu.ticketing.booking.persistence.BookingPersistenceAdapter;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Use cases called from the REST API.
 * Calls to Catalog and to the payment provider happen OUTSIDE the database transaction:
 * we do not hold a DB connection while waiting for another service. Only "save + publish
 * Spring event" runs in a transaction (TransactionTemplate), so the Kafka message is sent
 * only after the row is committed (@TransactionalEventListener AFTER_COMMIT, Kafka step).
 */
@Service
public class BookingService {

    private final BookingPersistenceAdapter bookings;
    private final CatalogPort catalog;
    private final PaymentProvider payments;
    private final CardFingerprinter fingerprinter;
    private final ApplicationEventPublisher events;
    private final TransactionTemplate transaction;
    private final Clock clock;

    public BookingService(BookingPersistenceAdapter bookings, CatalogPort catalog, PaymentProvider payments,
                          CardFingerprinter fingerprinter, ApplicationEventPublisher events,
                          TransactionTemplate transaction, Clock clock) {
        this.bookings = bookings;
        this.catalog = catalog;
        this.payments = payments;
        this.fingerprinter = fingerprinter;
        this.events = events;
        this.transaction = transaction;
        this.clock = clock;
    }

    /** POST /bookings. buyerId comes from the JWT (sub), never from the request body. */
    public Booking create(String buyerId, Long eventId, List<Long> seatIds, String cardNumber) {
        CatalogEvent event = catalog.findEvent(eventId);
        if (!event.onSale()) {
            throw new BookingRuleViolationException("Event " + eventId + " is not on sale");
        }
        List<BookingItem> items = toItems(event, seatIds);
        Booking.checkSeatRules(items);          // max 6 seats BEFORE any money is reserved
        Money total = Booking.totalOf(items);
        UUID bookingId = UUID.randomUUID();

        String reference = payments.authorize(cardNumber, total, bookingId.toString());
        var payment = new PaymentInfo(CardNumbers.last4(cardNumber), fingerprinter.fingerprint(cardNumber), reference);
        // From here on the card number is not used any more; it is never stored.

        try {
            return transaction.execute(status -> {
                Booking booking = Booking.create(bookingId, buyerId, eventId, event.startsAt(),
                        items, payment, clock.instant());
                Booking saved = bookings.save(booking);
                events.publishEvent(BookingRequested.of(bookingId, eventId, seatIds(saved)));
                return saved;
            });
        } catch (RuntimeException e) {
            payments.voidAuthorization(reference); // do not keep money reserved for a booking that was not saved
            throw e;
        }
    }

    public Booking get(UUID id) {
        return bookings.findById(id).orElseThrow(() -> new BookingNotFoundException(id));
    }

    /** buyerId == null means "all buyers" (ADMIN); the web layer decides which one to pass. */
    public Page<Booking> search(String buyerId, BookingStatus status, Long eventId, Pageable pageable) {
        return bookings.search(buyerId, status, eventId, pageable);
    }

    /**
     * Customer cancel. PENDING: void the authorization. CONFIRMED: 24 h rule, then refund;
     * if the refund fails (PaymentUnavailableException -> 503) the booking stays CONFIRMED.
     */
    public Booking cancel(UUID id) {
        Booking booking = get(id);
        Instant now = clock.instant();
        String reference = booking.getPayment().reference();

        if (booking.getStatus() == BookingStatus.PENDING) {
            payments.voidAuthorization(reference);
            booking.cancelBeforeCapture();
        } else {
            booking.checkCustomerCanCancelConfirmed(now);   // 409 if < 24 h or not CONFIRMED
            payments.refund(reference, booking.getTotal(), "refund-" + id);
            booking.cancelAfterRefund(now);
        }

        return transaction.execute(status -> {
            Booking saved = bookings.save(booking);
            events.publishEvent(BookingCancelled.of(id, seatIds(saved), CancellationReason.CUSTOMER_CANCELLED));
            return saved;
        });
    }

    private static List<BookingItem> toItems(CatalogEvent event, List<Long> seatIds) {
        Map<Long, CatalogEvent.Seat> seatsById = event.seats().stream()
                .collect(Collectors.toMap(CatalogEvent.Seat::id, Function.identity()));
        return seatIds.stream()
                .map(seatId -> {
                    CatalogEvent.Seat seat = seatsById.get(seatId);
                    if (seat == null) {
                        throw new BookingRuleViolationException(
                                "Seat " + seatId + " does not belong to event " + event.id());
                    }
                    return new BookingItem(seat.id(), seat.label(), seat.price());
                })
                .toList();
    }

    static List<Long> seatIds(Booking booking) {
        return booking.getItems().stream().map(BookingItem::seatId).toList();
    }
}
