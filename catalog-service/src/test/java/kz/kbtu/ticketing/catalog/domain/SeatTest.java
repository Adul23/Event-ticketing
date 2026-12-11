package kz.kbtu.ticketing.catalog.domain;

import kz.kbtu.ticketing.catalog.support.TestData;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class SeatTest {

    private final UUID booking = UUID.randomUUID();
    private final UUID other = UUID.randomUUID();
    private final Seat seat = TestData.onSaleEvent(1).getSeats().getFirst();

    @Test
    void holdSellRelease() {
        seat.hold(booking);
        assertThat(seat.getStatus()).isEqualTo(SeatStatus.HELD);
        assertThat(seat.getBookingId()).isEqualTo(booking);

        seat.sell(booking);
        assertThat(seat.getStatus()).isEqualTo(SeatStatus.SOLD);

        seat.release(booking);
        assertThat(seat.getStatus()).isEqualTo(SeatStatus.AVAILABLE);
        assertThat(seat.getBookingId()).isNull();
    }

    @Test
    void holdingAgainForTheSameBookingIsHarmless() {
        seat.hold(booking);
        seat.hold(booking);
        assertThat(seat.getStatus()).isEqualTo(SeatStatus.HELD);
    }

    @Test
    void anotherBookingCannotTakeOrTouchTheSeat() {
        seat.hold(booking);

        assertThat(seat.isAvailableFor(other)).isFalse();
        assertThatThrownBy(() -> seat.hold(other)).isInstanceOf(SeatStateException.class);
        assertThatThrownBy(() -> seat.sell(other)).isInstanceOf(SeatStateException.class);
        assertThatThrownBy(() -> seat.release(other)).isInstanceOf(SeatStateException.class);
    }

    @Test
    void cannotSellWithoutHold() {
        assertThatThrownBy(() -> seat.sell(booking)).isInstanceOf(SeatStateException.class);
    }

    @Test
    void cannotReleaseAFreeSeat() {
        assertThatThrownBy(() -> seat.release(booking)).isInstanceOf(SeatStateException.class);
    }
}
