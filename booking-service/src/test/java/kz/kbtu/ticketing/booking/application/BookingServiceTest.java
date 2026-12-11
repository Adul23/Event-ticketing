package kz.kbtu.ticketing.booking.application;

import kz.kbtu.ticketing.booking.domain.Booking;
import kz.kbtu.ticketing.booking.domain.BookingItem;
import kz.kbtu.ticketing.booking.domain.BookingRuleViolationException;
import kz.kbtu.ticketing.booking.domain.BookingStateConflictException;
import kz.kbtu.ticketing.booking.domain.BookingStatus;
import kz.kbtu.ticketing.booking.domain.Money;
import kz.kbtu.ticketing.booking.domain.PaymentInfo;
import kz.kbtu.ticketing.booking.domain.PaymentStatus;
import kz.kbtu.ticketing.booking.payment.CardFingerprinter;
import kz.kbtu.ticketing.booking.payment.PaymentProvider;
import kz.kbtu.ticketing.booking.payment.PaymentUnavailableException;
import kz.kbtu.ticketing.booking.persistence.BookingPersistenceAdapter;
import kz.kbtu.ticketing.common.events.BookingCancelled;
import kz.kbtu.ticketing.common.events.BookingRequested;
import kz.kbtu.ticketing.common.events.CancellationReason;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.transaction.support.TransactionCallback;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.LongStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.never;

@ExtendWith(MockitoExtension.class)
class BookingServiceTest {

    private static final Instant NOW = Instant.parse("2027-03-01T12:00:00Z");
    private static final String CARD = "4242 4242 4242 4242";

    @Mock BookingPersistenceAdapter bookings;
    @Mock CatalogPort catalog;
    @Mock PaymentProvider payments;
    @Mock CardFingerprinter fingerprinter;
    @Mock ApplicationEventPublisher events;
    @Mock TransactionTemplate transaction;

    BookingService service;

    @BeforeEach
    void setUp() {
        service = new BookingService(bookings, catalog, payments, fingerprinter, events, transaction,
                Clock.fixed(NOW, ZoneOffset.UTC));
    }

    /** The mocked TransactionTemplate just runs the code it is given. */
    private void transactionRunsCallback() {
        given(transaction.execute(any())).willAnswer(inv ->
                inv.<TransactionCallback<?>>getArgument(0).doInTransaction(null));
    }

    private static CatalogEvent eventWithSeats(int count, boolean onSale) {
        var seats = LongStream.rangeClosed(1, count)
                .mapToObj(i -> new CatalogEvent.Seat(i, "A-" + i, Money.of("15000", "KZT")))
                .toList();
        return new CatalogEvent(7L, NOW.plus(Duration.ofDays(10)), onSale, seats);
    }

    private static Booking booking(Instant startsAt) {
        var items = List.of(new BookingItem(1L, "A-1", Money.of("15000", "KZT")));
        return Booking.create(UUID.randomUUID(), "customer-1", 7L, startsAt, items,
                new PaymentInfo("4242", "f".repeat(64), "stub-ref"), NOW.minus(Duration.ofDays(1)));
    }

    // ---- create ----

    @Test
    void createAuthorizesSavesAndPublishesBookingRequested() {
        // given
        given(catalog.findEvent(7L)).willReturn(eventWithSeats(3, true));
        given(payments.authorize(eq(CARD), eq(Money.of("30000", "KZT")), anyString())).willReturn("stub-ref");
        given(fingerprinter.fingerprint(CARD)).willReturn("f".repeat(64));
        given(bookings.save(any())).willAnswer(inv -> inv.getArgument(0));
        transactionRunsCallback();

        // when
        Booking booking = service.create("customer-1", 7L, List.of(1L, 2L), CARD);

        // then
        assertThat(booking.getStatus()).isEqualTo(BookingStatus.PENDING);
        assertThat(booking.getBuyerId()).isEqualTo("customer-1");
        assertThat(booking.getPayment().cardLast4()).isEqualTo("4242");
        assertThat(booking.getPayment().reference()).isEqualTo("stub-ref");
        // the idempotency key is the booking id
        then(payments).should().authorize(CARD, Money.of("30000", "KZT"), booking.getId().toString());

        var event = ArgumentCaptor.forClass(BookingRequested.class);
        then(events).should().publishEvent(event.capture());
        assertThat(event.getValue().bookingId()).isEqualTo(booking.getId());
        assertThat(event.getValue().seatIds()).containsExactly(1L, 2L);
        assertThat(event.getValue().buyerId()).isEqualTo("customer-1");
        assertThat(event.getValue().eventId()).isEqualTo(7L);
    }

    @Test
    void sevenSeatsAreRejectedBeforeAnyPayment() {
        given(catalog.findEvent(7L)).willReturn(eventWithSeats(7, true));

        assertThatThrownBy(() -> service.create("c", 7L, List.of(1L, 2L, 3L, 4L, 5L, 6L, 7L), CARD))
                .isInstanceOf(BookingRuleViolationException.class);
        then(payments).shouldHaveNoInteractions();
    }

    @Test
    void unknownSeatIsRejectedBeforeAnyPayment() {
        given(catalog.findEvent(7L)).willReturn(eventWithSeats(2, true));

        assertThatThrownBy(() -> service.create("c", 7L, List.of(99L), CARD))
                .isInstanceOf(BookingRuleViolationException.class)
                .hasMessageContaining("99");
        then(payments).shouldHaveNoInteractions();
    }

    @Test
    void eventNotOnSaleIsRejected() {
        given(catalog.findEvent(7L)).willReturn(eventWithSeats(2, false));

        assertThatThrownBy(() -> service.create("c", 7L, List.of(1L), CARD))
                .isInstanceOf(BookingRuleViolationException.class);
        then(payments).shouldHaveNoInteractions();
    }

    @Test
    void authorizationIsVoidedWhenSavingFails() {
        // given
        given(catalog.findEvent(7L)).willReturn(eventWithSeats(1, true));
        given(payments.authorize(anyString(), any(), anyString())).willReturn("stub-ref");
        given(fingerprinter.fingerprint(CARD)).willReturn("f".repeat(64));
        given(transaction.execute(any())).willThrow(new IllegalStateException("DB down"));

        // then
        assertThatThrownBy(() -> service.create("c", 7L, List.of(1L), CARD))
                .isInstanceOf(IllegalStateException.class);
        then(payments).should().voidAuthorization("stub-ref");
    }

    // ---- cancel ----

    @Test
    void cancelPendingVoidsAndPublishesBookingCancelled() {
        // given
        Booking pending = booking(NOW.plus(Duration.ofDays(10)));
        given(bookings.findById(pending.getId())).willReturn(Optional.of(pending));
        given(bookings.save(any())).willAnswer(inv -> inv.getArgument(0));
        transactionRunsCallback();

        // when
        Booking result = service.cancel(pending.getId());

        // then
        assertThat(result.getStatus()).isEqualTo(BookingStatus.CANCELLED);
        assertThat(result.getPaymentStatus()).isEqualTo(PaymentStatus.VOIDED);
        then(payments).should().voidAuthorization("stub-ref");
        then(payments).should(never()).refund(anyString(), any(), anyString());

        var event = ArgumentCaptor.forClass(BookingCancelled.class);
        then(events).should().publishEvent(event.capture());
        assertThat(event.getValue().reason()).isEqualTo(CancellationReason.CUSTOMER_CANCELLED);
    }

    @Test
    void cancelConfirmedRefundsWithRefundKeyThenCancels() {
        // given
        Booking confirmed = booking(NOW.plus(Duration.ofDays(10)));
        confirmed.confirm();
        given(bookings.findById(confirmed.getId())).willReturn(Optional.of(confirmed));
        given(bookings.save(any())).willAnswer(inv -> inv.getArgument(0));
        transactionRunsCallback();

        // when
        Booking result = service.cancel(confirmed.getId());

        // then
        then(payments).should().refund("stub-ref", Money.of("15000", "KZT"), "refund-" + confirmed.getId());
        assertThat(result.getStatus()).isEqualTo(BookingStatus.CANCELLED);
        assertThat(result.getPaymentStatus()).isEqualTo(PaymentStatus.REFUNDED);
    }

    @Test
    void refundFailureKeepsBookingConfirmed() {
        // given
        Booking confirmed = booking(NOW.plus(Duration.ofDays(10)));
        confirmed.confirm();
        given(bookings.findById(confirmed.getId())).willReturn(Optional.of(confirmed));
        willThrow(new PaymentUnavailableException("down"))
                .given(payments).refund(anyString(), any(), anyString());

        // then
        assertThatThrownBy(() -> service.cancel(confirmed.getId()))
                .isInstanceOf(PaymentUnavailableException.class);
        assertThat(confirmed.getStatus()).isEqualTo(BookingStatus.CONFIRMED);
        then(bookings).should(never()).save(any());
        then(events).shouldHaveNoInteractions();
    }

    @Test
    void cancelLessThan24hBeforeStartIsRejectedWithoutRefund() {
        Booking confirmed = booking(NOW.plus(Duration.ofHours(23)));
        confirmed.confirm();
        given(bookings.findById(confirmed.getId())).willReturn(Optional.of(confirmed));

        assertThatThrownBy(() -> service.cancel(confirmed.getId()))
                .isInstanceOf(BookingStateConflictException.class);
        then(payments).shouldHaveNoInteractions();
    }

    @Test
    void unknownBookingIsNotFound() {
        UUID id = UUID.randomUUID();
        given(bookings.findById(id)).willReturn(Optional.empty());

        assertThatThrownBy(() -> service.get(id)).isInstanceOf(BookingNotFoundException.class);
    }
}
