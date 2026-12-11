package kz.kbtu.ticketing.notification.messaging;

import kz.kbtu.ticketing.notification.events.BookingConfirmed;
import kz.kbtu.ticketing.notification.events.IgnoredEvent;
import org.apache.kafka.common.errors.SerializationException;
import org.apache.kafka.common.header.internals.RecordHeaders;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class BookingEventDeserializerTest {

    private final BookingEventDeserializer deserializer = new BookingEventDeserializer();

    private static RecordHeaders typeHeader(String type) {
        var headers = new RecordHeaders();
        headers.add(BookingEventDeserializer.TYPE_HEADER, type.getBytes(StandardCharsets.UTF_8));
        return headers;
    }

    private static byte[] json(String text) {
        return text.getBytes(StandardCharsets.UTF_8);
    }

    @Test
    void readsBookingsClassNameBySimpleNameAndIgnoresUnknownFields() {
        Object value = deserializer.deserialize("bookings.events",
                typeHeader("kz.kbtu.ticketing.booking.events.BookingConfirmed"),
                json("""
                        {"messageId":"0b8c7a2e-1111-4000-8000-000000000001",
                         "bookingId":"6f1c2a7e-0000-4000-8000-000000000001",
                         "buyerId":"buyer-1","startsAt":"2027-03-15T14:00:00Z",
                         "seatIds":[1,2],"amount":30000.00,"someNewField":"ignored"}
                        """));

        assertThat(value).isInstanceOfSatisfying(BookingConfirmed.class, e -> {
            assertThat(e.buyerId()).isEqualTo("buyer-1");
            assertThat(e.startsAt()).isEqualTo(Instant.parse("2027-03-15T14:00:00Z"));
            assertThat(e.seatIds()).containsExactly(1L, 2L);
        });
    }

    @Test
    void otherEventTypesAreIgnoredNotFailed() {
        Object value = deserializer.deserialize("bookings.events",
                typeHeader("kz.kbtu.ticketing.booking.events.BookingRequested"), json("{\"bookingId\":\"x\"}"));

        assertThat(value).isEqualTo(new IgnoredEvent("BookingRequested"));
    }

    @Test
    void brokenJsonFails() {
        assertThatThrownBy(() -> deserializer.deserialize("bookings.events", typeHeader("BookingConfirmed"),
                json("not json at all"))).isInstanceOf(SerializationException.class);
    }

    @Test
    void missingTypeHeaderFails() {
        assertThatThrownBy(() -> deserializer.deserialize("bookings.events", new RecordHeaders(), json("{}")))
                .isInstanceOf(SerializationException.class);
    }
}
