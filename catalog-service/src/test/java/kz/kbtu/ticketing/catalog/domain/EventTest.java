package kz.kbtu.ticketing.catalog.domain;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;

import static kz.kbtu.ticketing.catalog.support.TestData.NOW;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class EventTest {

    private final Instant startsAt = NOW.plus(10, ChronoUnit.DAYS);

    private Event draft() {
        return Event.draft("org-1", "Concert", null, "Hall", startsAt, "KZT", NOW);
    }

    @Test
    void newEventIsADraftAndNotOnSale() {
        Event event = draft();
        assertThat(event.getStatus()).isEqualTo(EventStatus.DRAFT);
        assertThat(event.isOnSale(NOW)).isFalse();
    }

    @Test
    void eventInThePastIsRefused() {
        assertThatThrownBy(() -> Event.draft("org-1", "Old", null, "Hall", NOW.minusSeconds(1), "KZT", NOW))
                .isInstanceOf(EventRuleException.class);
    }

    @Test
    void duplicateSeatLabelsAreRefused() {
        Event event = draft();
        var seat = new Event.NewSeat("A-1", BigDecimal.TEN);
        assertThatThrownBy(() -> event.addSeats(List.of(seat, seat))).isInstanceOf(EventRuleException.class);
    }

    @Test
    void priceWithMoreThanTwoDecimalsIsRefused() {
        Event event = draft();
        assertThatThrownBy(() -> event.addSeats(List.of(new Event.NewSeat("A-1", new BigDecimal("1.005")))))
                .isInstanceOf(EventRuleException.class);
    }

    @Test
    void lifecycle() {
        Event event = draft();
        event.addSeats(List.of(new Event.NewSeat("A-1", BigDecimal.TEN)));

        event.changeStatus(EventStatus.ON_SALE, NOW);
        assertThat(event.isOnSale(NOW)).isTrue();
        assertThat(event.isOnSale(startsAt)).isFalse();          // sales stop when it starts

        event.changeStatus(EventStatus.CLOSED, NOW);
        assertThat(event.isOnSale(NOW)).isFalse();
        event.changeStatus(EventStatus.ON_SALE, NOW);
        assertThatThrownBy(() -> event.changeStatus(EventStatus.DRAFT, NOW)).isInstanceOf(EventRuleException.class);
    }

    @Test
    void cannotSellAnEventWithoutSeats() {
        assertThatThrownBy(() -> draft().changeStatus(EventStatus.ON_SALE, NOW))
                .isInstanceOf(EventRuleException.class);
    }
}
