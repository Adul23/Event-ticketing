package kz.kbtu.ticketing.booking.application;

import kz.kbtu.ticketing.booking.domain.Booking;
import kz.kbtu.ticketing.booking.domain.BookingItem;
import kz.kbtu.ticketing.booking.domain.BookingStatus;
import kz.kbtu.ticketing.booking.domain.Money;
import kz.kbtu.ticketing.booking.domain.PaymentInfo;
import kz.kbtu.ticketing.booking.domain.PaymentStatus;
import kz.kbtu.ticketing.booking.payment.CaptureResult;
import kz.kbtu.ticketing.booking.payment.PaymentProvider;
import kz.kbtu.ticketing.booking.persistence.BookingPersistenceAdapter;
import kz.kbtu.ticketing.booking.persistence.ProcessedEventStore;
import kz.kbtu.ticketing.common.events.BookingCancelled;
import kz.kbtu.ticketing.common.events.BookingConfirmed;
import kz.kbtu.ticketing.common.events.CancellationReason;
import kz.kbtu.ticketing.common.events.RejectionReason;
import kz.kbtu.ticketing.common.events.SeatsHeld;
import kz.kbtu.ticketing.common.events.SeatsRejected;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;

@ExtendWith(MockitoExtension.class)
class BookingSagaServiceTest {

    @Mock BookingPersistenceAdapter bookings;
    @Mock ProcessedEventStore processedEvents;
    @Mock PaymentProvider payments;
    @Mock ApplicationEventPublisher events;
    @InjectMocks BookingSagaService saga;

    private final Booking booking = Booking.create(UUID.randomUUID(), "customer-1", 7L,
            Instant.now().plus(Duration.ofDays(10)),
            List.of(new BookingItem(1L, "A-1", Money.of("15000", "KZT"))),
            new PaymentInfo("0002", "f".repeat(64), "stub-ref"), Instant.now());

    private SeatsHeld seatsHeld() {
        given(processedEvents.markProcessed(any(), eq("SeatsHeld"))).willReturn(true);
        given(bookings.findById(booking.getId())).willReturn(Optional.of(booking));
        return SeatsHeld.of(booking.getId(), List.of(1L));
    }

    @Test
    void capturedPaymentConfirmsAndPublishesBookingConfirmed() {
        // given
        SeatsHeld event = seatsHeld();
        given(payments.capture("stub-ref", booking.getId().toString())).willReturn(CaptureResult.CAPTURED);

        // when
        saga.onSeatsHeld(event);

        // then
        assertThat(booking.getStatus()).isEqualTo(BookingStatus.CONFIRMED);
        then(bookings).should().save(booking);
        var published = ArgumentCaptor.forClass(BookingConfirmed.class);
        then(events).should().publishEvent(published.capture());
        assertThat(published.getValue().bookingId()).isEqualTo(booking.getId());
        assertThat(published.getValue().amount()).isEqualByComparingTo("15000");
    }

    @Test
    void declinedCaptureVoidsCancelsAndCompensates() {
        // given
        SeatsHeld event = seatsHeld();
        given(payments.capture("stub-ref", booking.getId().toString())).willReturn(CaptureResult.DECLINED);

        // when
        saga.onSeatsHeld(event);

        // then
        then(payments).should().voidAuthorization("stub-ref");
        assertThat(booking.getStatus()).isEqualTo(BookingStatus.CANCELLED);
        assertThat(booking.getPaymentStatus()).isEqualTo(PaymentStatus.DECLINED);

        var published = ArgumentCaptor.forClass(BookingCancelled.class);
        then(events).should().publishEvent(published.capture());
        assertThat(published.getValue().reason()).isEqualTo(CancellationReason.PAYMENT_DECLINED);
        assertThat(published.getValue().seatIds()).containsExactly(1L);
    }

    @Test
    void duplicateEventIsIgnored() {
        // given: processed_events already has this eventId
        given(processedEvents.markProcessed(any(), eq("SeatsHeld"))).willReturn(false);

        // when
        saga.onSeatsHeld(SeatsHeld.of(booking.getId(), List.of(1L)));

        // then
        then(bookings).shouldHaveNoInteractions();
        then(payments).shouldHaveNoInteractions();
        then(events).shouldHaveNoInteractions();
    }

    @Test
    void seatsHeldForAlreadyCancelledBookingDoesNotCapture() {
        // given
        booking.cancelBeforeCapture();
        SeatsHeld event = seatsHeld();

        // when
        saga.onSeatsHeld(event);

        // then
        then(payments).shouldHaveNoInteractions();
        then(events).shouldHaveNoInteractions();
    }

    @Test
    void seatsRejectedVoidsRejectsAndTellsNotification() {
        // given
        given(processedEvents.markProcessed(any(), eq("SeatsRejected"))).willReturn(true);
        given(bookings.findById(booking.getId())).willReturn(Optional.of(booking));

        // when
        saga.onSeatsRejected(SeatsRejected.of(booking.getId(), RejectionReason.NOT_AVAILABLE));

        // then
        then(payments).should().voidAuthorization("stub-ref");
        assertThat(booking.getStatus()).isEqualTo(BookingStatus.REJECTED);
        then(bookings).should().save(booking);
        var published = ArgumentCaptor.forClass(BookingCancelled.class);
        then(events).should().publishEvent(published.capture());
        assertThat(published.getValue().reason()).isEqualTo(CancellationReason.SEATS_REJECTED);
    }
}
