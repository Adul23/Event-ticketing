package kz.kbtu.ticketing.booking.payment;

import kz.kbtu.ticketing.booking.domain.Money;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class StubPaymentProviderTest {

    private static final Money AMOUNT = Money.of("15000", "KZT");

    private final StubPaymentProvider stub = new StubPaymentProvider();

    @Test
    void testCardPassesAuthorizationButCaptureIsDeclined() {
        // given
        String reference = stub.authorize("4000 0000 0000 0002", AMOUNT, "booking-1");

        // when
        CaptureResult result = stub.capture(reference, "booking-1");

        // then
        assertThat(result).isEqualTo(CaptureResult.DECLINED);
        assertThat(stub.chargeCount()).isZero();
    }

    @Test
    void sameIdempotencyKeyCapturedTwiceChargesOnce() {
        // given
        String reference = stub.authorize("4242 4242 4242 4242", AMOUNT, "booking-2");

        // when: Kafka redelivers SeatsHeld
        CaptureResult first = stub.capture(reference, "booking-2");
        CaptureResult second = stub.capture(reference, "booking-2");

        // then
        assertThat(first).isEqualTo(CaptureResult.CAPTURED);
        assertThat(second).isEqualTo(CaptureResult.CAPTURED);
        assertThat(stub.chargeCount()).isEqualTo(1);
    }

    @Test
    void sameIdempotencyKeyRefundedTwiceRefundsOnce() {
        String reference = stub.authorize("4242 4242 4242 4242", AMOUNT, "booking-3");
        stub.capture(reference, "booking-3");

        stub.refund(reference, AMOUNT, "refund-booking-3");
        stub.refund(reference, AMOUNT, "refund-booking-3");

        assertThat(stub.refundCount()).isEqualTo(1);
    }

    @Test
    void sameKeyAuthorizedTwiceGivesSameReference() {
        String first = stub.authorize("4242 4242 4242 4242", AMOUNT, "booking-4");
        String second = stub.authorize("4242 4242 4242 4242", AMOUNT, "booking-4");

        assertThat(second).isEqualTo(first);
    }

    @Test
    void voidedAuthorizationCannotBeCaptured() {
        String reference = stub.authorize("4242 4242 4242 4242", AMOUNT, "booking-5");
        stub.voidAuthorization(reference);

        assertThat(stub.capture(reference, "booking-5")).isEqualTo(CaptureResult.DECLINED);
    }

    @Test
    void malformedCardIsRejected() {
        assertThatThrownBy(() -> stub.authorize("4242 4242 4242 4241", AMOUNT, "k")) // wrong Luhn digit
                .isInstanceOf(PaymentRejectedException.class);
        assertThatThrownBy(() -> stub.authorize("abc", AMOUNT, "k"))
                .isInstanceOf(PaymentRejectedException.class);
    }

    @Test
    void expiredTestCardIsRejected() {
        assertThatThrownBy(() -> stub.authorize("4000 0000 0000 0069", AMOUNT, "k"))
                .isInstanceOf(PaymentRejectedException.class)
                .hasMessageContaining("expired");
    }
}
