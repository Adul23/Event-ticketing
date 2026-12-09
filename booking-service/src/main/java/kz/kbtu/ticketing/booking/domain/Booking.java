package kz.kbtu.ticketing.booking.domain;

import java.time.Duration;
import java.time.Instant;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * Aggregate root. Every status change is a method here, so a service can never
 * just "set" a status: the rules below always run.
 *
 * <pre>
 * PENDING --confirm()--------------------> CONFIRMED --cancelAfterRefund()--> CANCELLED
 *    |--reject()------------------------> REJECTED
 *    |--cancelAfterPaymentDeclined()----> CANCELLED
 *    '--cancelBeforeCapture()-----------> CANCELLED
 * </pre>
 * Calling the payment provider (capture / void / refund) is done by the application layer
 * before it calls these methods; the domain only records the result.
 */
public class Booking {

    public static final int MAX_SEATS = 6;
    public static final Duration CANCEL_DEADLINE = Duration.ofHours(24);

    private final UUID id;
    private final String buyerId;
    private final Long eventId;
    private final Instant eventStartsAt;
    private final List<BookingItem> items;
    private final Money total;
    private final PaymentInfo payment;
    private final Instant createdAt;
    private final Long version;

    private BookingStatus status;
    private PaymentStatus paymentStatus;
    private StatusReason statusReason;

    private Booking(UUID id, String buyerId, Long eventId, Instant eventStartsAt,
                    List<BookingItem> items, PaymentInfo payment, Instant createdAt, Long version,
                    BookingStatus status, PaymentStatus paymentStatus, StatusReason statusReason) {
        this.id = Objects.requireNonNull(id, "id");
        this.buyerId = Objects.requireNonNull(buyerId, "buyerId");
        this.eventId = Objects.requireNonNull(eventId, "eventId");
        this.eventStartsAt = Objects.requireNonNull(eventStartsAt, "eventStartsAt");
        this.items = List.copyOf(items);
        this.total = totalOf(this.items);
        this.payment = Objects.requireNonNull(payment, "payment");
        this.createdAt = Objects.requireNonNull(createdAt, "createdAt");
        this.version = version;
        this.status = Objects.requireNonNull(status, "status");
        this.paymentStatus = Objects.requireNonNull(paymentStatus, "paymentStatus");
        this.statusReason = statusReason;
    }

    /** A new booking after the payment was authorized. Checks the seat rules. */
    public static Booking create(UUID id, String buyerId, Long eventId, Instant eventStartsAt,
                                 List<BookingItem> items, PaymentInfo payment, Instant now) {
        checkSeatRules(items);
        return new Booking(id, buyerId, eventId, eventStartsAt, items, payment, now, null,
                BookingStatus.PENDING, PaymentStatus.AUTHORIZED, null);
    }

    /** Rebuilds a booking loaded from the database. Used only by the persistence mapper. */
    public static Booking restore(UUID id, String buyerId, Long eventId, Instant eventStartsAt,
                                  List<BookingItem> items, PaymentInfo payment, Instant createdAt,
                                  Long version, BookingStatus status, PaymentStatus paymentStatus,
                                  StatusReason statusReason) {
        return new Booking(id, buyerId, eventId, eventStartsAt, items, payment, createdAt, version,
                status, paymentStatus, statusReason);
    }

    // ---- saga steps (triggered by Kafka) ----

    /** SeatsHeld + capture succeeded. */
    public void confirm() {
        requireStatus(BookingStatus.PENDING, "confirm");
        requirePaymentStatus(PaymentStatus.AUTHORIZED, "confirm");
        status = BookingStatus.CONFIRMED;
        paymentStatus = PaymentStatus.CAPTURED;
    }

    /** SeatsRejected; the authorization was voided. Nothing to compensate. */
    public void reject() {
        requireStatus(BookingStatus.PENDING, "reject");
        status = BookingStatus.REJECTED;
        paymentStatus = PaymentStatus.VOIDED;
        statusReason = StatusReason.SEATS_REJECTED;
    }

    /** SeatsHeld but capture was declined; the authorization was voided. Catalog must release the seats. */
    public void cancelAfterPaymentDeclined() {
        requireStatus(BookingStatus.PENDING, "cancel after payment declined");
        requirePaymentStatus(PaymentStatus.AUTHORIZED, "cancel after payment declined");
        status = BookingStatus.CANCELLED;
        paymentStatus = PaymentStatus.DECLINED;
        statusReason = StatusReason.PAYMENT_DECLINED;
    }

    // ---- customer cancel ----

    /** Customer cancels before capture; the authorization was voided. No 24 h rule yet. */
    public void cancelBeforeCapture() {
        requireStatus(BookingStatus.PENDING, "cancel before capture");
        status = BookingStatus.CANCELLED;
        paymentStatus = PaymentStatus.VOIDED;
        statusReason = StatusReason.CUSTOMER_CANCELLED;
    }

    /**
     * Rule: a customer may cancel a CONFIRMED booking only at least 24 h before the start.
     * Called before the refund, so we never refund a booking we are not allowed to cancel.
     */
    public void checkCustomerCanCancelConfirmed(Instant now) {
        requireStatus(BookingStatus.CONFIRMED, "cancel");
        Instant deadline = eventStartsAt.minus(CANCEL_DEADLINE);
        if (now.isAfter(deadline)) {
            throw new BookingStateConflictException(
                    "A confirmed booking can be cancelled only until " + deadline
                            + " (24 h before the event starts)");
        }
    }

    /** The refund succeeded: only now the booking becomes CANCELLED. */
    public void cancelAfterRefund(Instant now) {
        checkCustomerCanCancelConfirmed(now);
        requirePaymentStatus(PaymentStatus.CAPTURED, "refund");
        status = BookingStatus.CANCELLED;
        paymentStatus = PaymentStatus.REFUNDED;
        statusReason = StatusReason.CUSTOMER_CANCELLED;
    }

    public boolean isOwnedBy(String userId) {
        return buyerId.equals(userId);
    }

    // ---- helpers ----

    /** Max 6 seats, at least 1, no duplicates. Public so the service can check before charging. */
    public static void checkSeatRules(List<BookingItem> items) {
        if (items == null || items.isEmpty()) {
            throw new BookingRuleViolationException("A booking needs at least one seat");
        }
        if (items.size() > MAX_SEATS) {
            throw new BookingRuleViolationException(
                    "A booking can have at most " + MAX_SEATS + " seats, got " + items.size());
        }
        var seatIds = new HashSet<Long>();
        for (BookingItem item : items) {
            if (!seatIds.add(item.seatId())) {
                throw new BookingRuleViolationException("Seat " + item.seatId() + " is listed twice");
            }
        }
    }

    public static Money totalOf(List<BookingItem> items) {
        Money total = Money.zero(items.getFirst().price().currency());
        for (BookingItem item : items) {
            total = total.plus(item.price()); // throws if currencies differ
        }
        return total;
    }

    private void requireStatus(BookingStatus expected, String action) {
        if (status != expected) {
            throw new BookingStateConflictException(
                    "Cannot " + action + " a booking in status " + status);
        }
    }

    private void requirePaymentStatus(PaymentStatus expected, String action) {
        if (paymentStatus != expected) {
            throw new BookingStateConflictException(
                    "Cannot " + action + " when payment is " + paymentStatus);
        }
    }

    // ---- getters (no setters on purpose) ----

    public UUID getId() { return id; }
    public String getBuyerId() { return buyerId; }
    public Long getEventId() { return eventId; }
    public Instant getEventStartsAt() { return eventStartsAt; }
    public List<BookingItem> getItems() { return items; }
    public Money getTotal() { return total; }
    public PaymentInfo getPayment() { return payment; }
    public Instant getCreatedAt() { return createdAt; }
    public Long getVersion() { return version; }
    public BookingStatus getStatus() { return status; }
    public PaymentStatus getPaymentStatus() { return paymentStatus; }
    public StatusReason getStatusReason() { return statusReason; }
}
