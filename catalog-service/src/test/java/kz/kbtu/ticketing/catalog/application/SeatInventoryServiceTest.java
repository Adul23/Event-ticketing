package kz.kbtu.ticketing.catalog.application;

import kz.kbtu.ticketing.catalog.domain.Event;
import kz.kbtu.ticketing.catalog.domain.EventStatus;
import kz.kbtu.ticketing.catalog.domain.SeatStatus;
import kz.kbtu.ticketing.catalog.persistence.EventRepository;
import kz.kbtu.ticketing.catalog.persistence.OutboxStore;
import kz.kbtu.ticketing.catalog.persistence.ProcessedEventStore;
import kz.kbtu.ticketing.catalog.persistence.SeatRepository;
import kz.kbtu.ticketing.common.events.BookingCancelled;
import kz.kbtu.ticketing.common.events.BookingConfirmed;
import kz.kbtu.ticketing.common.events.BookingRequested;
import kz.kbtu.ticketing.common.events.CancellationReason;
import kz.kbtu.ticketing.common.events.IntegrationEvent;
import kz.kbtu.ticketing.common.events.RejectionReason;
import kz.kbtu.ticketing.common.events.SeatsHeld;
import kz.kbtu.ticketing.common.events.SeatsRejected;
import kz.kbtu.ticketing.common.events.Topics;
import kz.kbtu.ticketing.catalog.support.TestData;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static kz.kbtu.ticketing.catalog.support.TestData.NOW;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class SeatInventoryServiceTest {

    private final EventRepository events = mock(EventRepository.class);
    private final SeatRepository seats = mock(SeatRepository.class);
    private final ProcessedEventStore processed = mock(ProcessedEventStore.class);
    private final OutboxStore outbox = mock(OutboxStore.class);
    private final SeatInventoryService service = new SeatInventoryService(events, seats, processed, outbox,
            Clock.fixed(NOW, ZoneOffset.UTC));

    private final UUID booking = UUID.randomUUID();
    private Event event;

    @BeforeEach
    void setUp() {
        event = TestData.onSaleEvent(5);
        when(processed.markProcessed(any(), anyString())).thenReturn(true);
        when(events.findById(1L)).thenReturn(Optional.of(event));
    }

    private BookingRequested request(Long eventId, Long... seatIds) {
        return new BookingRequested(UUID.randomUUID(), booking, eventId, List.of(seatIds), "customer",
                Instant.now(), 1);
    }

    private IntegrationEvent answer() {
        ArgumentCaptor<IntegrationEvent> captor = ArgumentCaptor.forClass(IntegrationEvent.class);
        verify(outbox).add(eq(Topics.SEATS), captor.capture());
        return captor.getValue();
    }

    @Test
    void holdsAllFreeSeatsAndAnswersSeatsHeld() {
        when(seats.lockAllById(List.of(1L, 2L))).thenReturn(TestData.seats(event, 1, 2));

        service.onBookingRequested(request(1L, 2L, 1L, 2L));       // duplicates and order do not matter

        assertThat(TestData.seats(event, 1, 2)).allMatch(s -> s.getStatus() == SeatStatus.HELD);
        assertThat(answer()).isInstanceOfSatisfying(SeatsHeld.class, held -> {
            assertThat(held.bookingId()).isEqualTo(booking);
            assertThat(held.seatIds()).containsExactly(1L, 2L);
        });
    }

    @Test
    void allOrNothingWhenOneSeatIsTaken() {
        TestData.seats(event, 2).getFirst().hold(UUID.randomUUID());
        when(seats.lockAllById(List.of(1L, 2L))).thenReturn(TestData.seats(event, 1, 2));

        service.onBookingRequested(request(1L, 1L, 2L));

        assertThat(TestData.seats(event, 1).getFirst().getStatus()).isEqualTo(SeatStatus.AVAILABLE);
        assertThat(answer()).isInstanceOfSatisfying(SeatsRejected.class,
                r -> assertThat(r.reason()).isEqualTo(RejectionReason.NOT_AVAILABLE));
    }

    @Test
    void unknownSeatIsNotFound() {
        when(seats.lockAllById(List.of(1L, 99L))).thenReturn(TestData.seats(event, 1));

        service.onBookingRequested(request(1L, 1L, 99L));

        assertThat(answer()).isInstanceOfSatisfying(SeatsRejected.class,
                r -> assertThat(r.reason()).isEqualTo(RejectionReason.NOT_FOUND));
    }

    @Test
    void unknownEventIsNotFound() {
        when(events.findById(42L)).thenReturn(Optional.empty());

        service.onBookingRequested(request(42L, 1L));

        assertThat(answer()).isInstanceOfSatisfying(SeatsRejected.class,
                r -> assertThat(r.reason()).isEqualTo(RejectionReason.NOT_FOUND));
        verify(seats, never()).lockAllById(anyCollection());
    }

    @Test
    void seatOfAnotherEventIsNotFound() {
        when(events.findById(2L)).thenReturn(Optional.of(event));
        when(seats.lockAllById(List.of(1L))).thenReturn(TestData.seats(event, 1));   // seat 1 belongs to event 1

        service.onBookingRequested(request(2L, 1L));

        assertThat(answer()).isInstanceOfSatisfying(SeatsRejected.class,
                r -> assertThat(r.reason()).isEqualTo(RejectionReason.NOT_FOUND));
    }

    @Test
    void closedEventIsNotAvailable() {
        event.changeStatus(EventStatus.CLOSED, NOW);
        when(seats.lockAllById(List.of(1L))).thenReturn(TestData.seats(event, 1));

        service.onBookingRequested(request(1L, 1L));

        assertThat(answer()).isInstanceOfSatisfying(SeatsRejected.class,
                r -> assertThat(r.reason()).isEqualTo(RejectionReason.NOT_AVAILABLE));
    }

    @Test
    void duplicateMessageChangesNothing() {
        when(processed.markProcessed(any(), anyString())).thenReturn(false);

        service.onBookingRequested(request(1L, 1L));

        verifyNoInteractions(seats, outbox);
    }

    @Test
    void confirmSellsTheHeldSeats() {
        TestData.seats(event, 1, 2).forEach(s -> s.hold(booking));
        when(seats.lockAllByBookingId(booking)).thenReturn(TestData.seats(event, 1, 2));

        service.onBookingConfirmed(confirmed());

        assertThat(TestData.seats(event, 1, 2)).allMatch(s -> s.getStatus() == SeatStatus.SOLD);
    }

    @Test
    void customerCancelReleasesSoldSeats() {
        TestData.seats(event, 1).forEach(s -> {
            s.hold(booking);
            s.sell(booking);
        });
        when(seats.lockAllByBookingId(booking)).thenReturn(TestData.seats(event, 1));

        service.onBookingCancelled(cancelled(CancellationReason.CUSTOMER_CANCELLED));

        assertThat(TestData.seats(event, 1).getFirst().getStatus()).isEqualTo(SeatStatus.AVAILABLE);
    }

    @Test
    void paymentDeclinedReleasesHeldSeats() {
        TestData.seats(event, 1).getFirst().hold(booking);
        when(seats.lockAllByBookingId(booking)).thenReturn(TestData.seats(event, 1));

        service.onBookingCancelled(cancelled(CancellationReason.PAYMENT_DECLINED));

        assertThat(TestData.seats(event, 1).getFirst().getStatus()).isEqualTo(SeatStatus.AVAILABLE);
    }

    @Test
    void seatsRejectedCancellationTouchesNothing() {
        service.onBookingCancelled(cancelled(CancellationReason.SEATS_REJECTED));

        verifyNoInteractions(seats);
    }

    private BookingConfirmed confirmed() {
        return new BookingConfirmed(UUID.randomUUID(), booking, "customer", null, 1L, null, null,
                List.of(1L, 2L), null, null, Instant.now(), 1);
    }

    private BookingCancelled cancelled(CancellationReason reason) {
        return new BookingCancelled(UUID.randomUUID(), booking, "customer", null, 1L, null, null,
                List.of(1L), null, null, reason, Instant.now(), 1);
    }
}
