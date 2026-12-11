package kz.kbtu.ticketing.catalog.support;

import kz.kbtu.ticketing.catalog.domain.Event;
import kz.kbtu.ticketing.catalog.domain.EventStatus;
import kz.kbtu.ticketing.catalog.domain.Seat;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;

/** Events with ids, as if loaded from the database. */
public final class TestData {

    public static final Instant NOW = Instant.parse("2026-12-11T10:00:00Z");

    private TestData() {
    }

    /** Event id 1, ON_SALE, seats with ids 1..seatCount priced 15000.00. */
    public static Event onSaleEvent(int seatCount) {
        Event event = Event.draft("organizer-demo-id", "Concert", null, "Hall",
                NOW.plus(30, ChronoUnit.DAYS), "KZT", NOW.minusSeconds(60));
        event.addSeats(java.util.stream.IntStream.rangeClosed(1, seatCount)
                .mapToObj(i -> new Event.NewSeat("A-" + i, new BigDecimal("15000.00")))
                .toList());
        ReflectionTestUtils.setField(event, "id", 1L);
        long id = 1;
        for (Seat seat : event.getSeats()) {
            ReflectionTestUtils.setField(seat, "id", id++);
        }
        event.changeStatus(EventStatus.ON_SALE, NOW);
        return event;
    }

    public static List<Seat> seats(Event event, long... ids) {
        return java.util.Arrays.stream(ids)
                .mapToObj(id -> event.getSeats().stream().filter(s -> s.getId() == id).findFirst().orElseThrow())
                .toList();
    }
}
