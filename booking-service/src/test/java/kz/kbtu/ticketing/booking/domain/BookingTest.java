package kz.kbtu.ticketing.booking.domain;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.stream.LongStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class BookingTest {

    private static final Instant NOW = Instant.parse("2027-03-01T12:00:00Z");
    private static final Instant STARTS_AT = NOW.plus(Duration.ofDays(10));
    private static final PaymentInfo PAYMENT = new PaymentInfo("4242", "a".repeat(64), "stub-123");

    // ---- helpers ----

    private static List<BookingItem> seats(int count) {
        return LongStream.rangeClosed(1, count)
                .mapToObj(i -> new BookingItem(i, "A-" + i, Money.of("15000", "KZT")))
                .toList();
    }

    private static Booking pendingBooking(Instant startsAt) {
        return Booking.create(UUID.randomUUID(), "customer-1", 7L, startsAt, seats(2), PAYMENT, NOW);
    }

    private static Booking confirmedBooking(Instant startsAt) {
        Booking booking = pendingBooking(startsAt);
        booking.confirm();
        return booking;
    }

    @Nested
    class Create {

        @Test
        void newBookingIsPendingWithAuthorizedPaymentAndTotal() {
            // when
            Booking booking = pendingBooking(STARTS_AT);

            // then
            assertThat(booking.getStatus()).isEqualTo(BookingStatus.PENDING);
            assertThat(booking.getPaymentStatus()).isEqualTo(PaymentStatus.AUTHORIZED);
            assertThat(booking.getTotal()).isEqualTo(Money.of("30000", "KZT"));
            assertThat(booking.isOwnedBy("customer-1")).isTrue();
            assertThat(booking.isOwnedBy("someone-else")).isFalse();
        }

        @Test
        void sixSeatsAreAllowed() {
            Booking booking = Booking.create(UUID.randomUUID(), "c", 7L, STARTS_AT, seats(6), PAYMENT, NOW);

            assertThat(booking.getItems()).hasSize(6);
        }

        @Test
        void sevenSeatsAreRejected() {
            assertThatThrownBy(() ->
                    Booking.create(UUID.randomUUID(), "c", 7L, STARTS_AT, seats(7), PAYMENT, NOW))
                    .isInstanceOf(BookingRuleViolationException.class)
                    .hasMessageContaining("at most 6");
        }

        @Test
        void noSeatsAreRejected() {
            assertThatThrownBy(() ->
                    Booking.create(UUID.randomUUID(), "c", 7L, STARTS_AT, List.of(), PAYMENT, NOW))
                    .isInstanceOf(BookingRuleViolationException.class);
        }

        @Test
        void sameSeatTwiceIsRejected() {
            // given
            var seat = new BookingItem(1L, "A-1", Money.of("100", "KZT"));

            // then
            assertThatThrownBy(() ->
                    Booking.create(UUID.randomUUID(), "c", 7L, STARTS_AT, List.of(seat, seat), PAYMENT, NOW))
                    .isInstanceOf(BookingRuleViolationException.class);
        }
    }

    @Nested
    class Saga {

        @Test
        void confirmCapturesPayment() {
            // given
            Booking booking = pendingBooking(STARTS_AT);

            // when
            booking.confirm();

            // then
            assertThat(booking.getStatus()).isEqualTo(BookingStatus.CONFIRMED);
            assertThat(booking.getPaymentStatus()).isEqualTo(PaymentStatus.CAPTURED);
        }

        @Test
        void confirmTwiceIsAConflict() {
            Booking booking = confirmedBooking(STARTS_AT);

            assertThatThrownBy(booking::confirm).isInstanceOf(BookingStateConflictException.class);
        }

        @Test
        void seatsRejectedMakesBookingRejectedAndVoidsPayment() {
            Booking booking = pendingBooking(STARTS_AT);

            booking.reject();

            assertThat(booking.getStatus()).isEqualTo(BookingStatus.REJECTED);
            assertThat(booking.getPaymentStatus()).isEqualTo(PaymentStatus.VOIDED);
            assertThat(booking.getStatusReason()).isEqualTo(StatusReason.SEATS_REJECTED);
        }

        @Test
        void declinedCaptureCancelsBooking() {
            Booking booking = pendingBooking(STARTS_AT);

            booking.cancelAfterPaymentDeclined();

            assertThat(booking.getStatus()).isEqualTo(BookingStatus.CANCELLED);
            assertThat(booking.getPaymentStatus()).isEqualTo(PaymentStatus.DECLINED);
            assertThat(booking.getStatusReason()).isEqualTo(StatusReason.PAYMENT_DECLINED);
        }

        @Test
        void lateSeatsHeldForACancelledBookingIsAConflict() {
            // given: the customer cancelled before Catalog answered
            Booking booking = pendingBooking(STARTS_AT);
            booking.cancelBeforeCapture();

            // then: a late SeatsHeld must not confirm it
            assertThatThrownBy(booking::confirm).isInstanceOf(BookingStateConflictException.class);
        }
    }

    @Nested
    class CustomerCancel {

        @Test
        void pendingBookingIsCancelledWithVoidNotRefund() {
            Booking booking = pendingBooking(STARTS_AT);

            booking.cancelBeforeCapture();

            assertThat(booking.getStatus()).isEqualTo(BookingStatus.CANCELLED);
            assertThat(booking.getPaymentStatus()).isEqualTo(PaymentStatus.VOIDED);
            assertThat(booking.getStatusReason()).isEqualTo(StatusReason.CUSTOMER_CANCELLED);
        }

        @Test
        void confirmedBookingCanBeCancelledExactly24hBeforeStart() {
            // given
            Booking booking = confirmedBooking(NOW.plus(Duration.ofHours(24)));

            // when
            booking.cancelAfterRefund(NOW);

            // then
            assertThat(booking.getStatus()).isEqualTo(BookingStatus.CANCELLED);
            assertThat(booking.getPaymentStatus()).isEqualTo(PaymentStatus.REFUNDED);
            assertThat(booking.getStatusReason()).isEqualTo(StatusReason.CUSTOMER_CANCELLED);
        }

        @Test
        void cancelLessThan24hBeforeStartIsAConflict() {
            // given: event starts in 23 h 59 min
            Booking booking = confirmedBooking(NOW.plus(Duration.ofHours(24)).minusSeconds(60));

            // then: rejected before any refund is attempted
            assertThatThrownBy(() -> booking.checkCustomerCanCancelConfirmed(NOW))
                    .isInstanceOf(BookingStateConflictException.class)
                    .hasMessageContaining("24 h");
            assertThat(booking.getStatus()).isEqualTo(BookingStatus.CONFIRMED);
        }

        @Test
        void refundOnlyFromCapturedPayment() {
            // given: payment is only AUTHORIZED
            Booking booking = pendingBooking(STARTS_AT);

            // then
            assertThatThrownBy(() -> booking.cancelAfterRefund(NOW))
                    .isInstanceOf(BookingStateConflictException.class);
            assertThat(booking.getPaymentStatus()).isEqualTo(PaymentStatus.AUTHORIZED);
        }

        @Test
        void refundTwiceIsAConflict() {
            // given
            Booking booking = confirmedBooking(STARTS_AT);
            booking.cancelAfterRefund(NOW);

            // then
            assertThatThrownBy(() -> booking.cancelAfterRefund(NOW))
                    .isInstanceOf(BookingStateConflictException.class);
        }

        @Test
        void rejectedBookingCannotBeCancelled() {
            Booking booking = pendingBooking(STARTS_AT);
            booking.reject();

            assertThatThrownBy(booking::cancelBeforeCapture)
                    .isInstanceOf(BookingStateConflictException.class);
        }
    }
}
