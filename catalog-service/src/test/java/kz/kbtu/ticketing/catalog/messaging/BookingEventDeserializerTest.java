package kz.kbtu.ticketing.catalog.messaging;

import kz.kbtu.ticketing.common.events.BookingRequested;
import kz.kbtu.ticketing.common.events.Topics;
import org.apache.kafka.common.errors.SerializationException;
import org.apache.kafka.common.header.internals.RecordHeaders;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class BookingEventDeserializerTest {

    private final BookingEventDeserializer deserializer = new BookingEventDeserializer();

    private static RecordHeaders type(String type) {
        RecordHeaders headers = new RecordHeaders();
        headers.add(Topics.TYPE_HEADER, type.getBytes(StandardCharsets.UTF_8));
        return headers;
    }

    @Test
    void readsBookingRequestedWhateverThePackageOfTheProducer() {
        UUID bookingId = UUID.randomUUID();
        String json = """
                {"messageId":"%s","bookingId":"%s","eventId":1,"seatIds":[3,4],"buyerId":"c",
                 "occurredAt":"2026-12-11T10:00:00Z","schemaVersion":1}
                """.formatted(UUID.randomUUID(), bookingId);

        Object value = deserializer.deserialize(Topics.BOOKINGS,
                type("kz.kbtu.ticketing.booking.events.BookingRequested"), json.getBytes(StandardCharsets.UTF_8));

        assertThat(value).isInstanceOfSatisfying(BookingRequested.class, r -> {
            assertThat(r.bookingId()).isEqualTo(bookingId);
            assertThat(r.seatIds()).containsExactly(3L, 4L);
        });
    }

    @Test
    void unknownTypeIsIgnored() {
        Object value = deserializer.deserialize(Topics.BOOKINGS, type("PaymentCaptured"), "{}".getBytes());

        assertThat(value).isEqualTo(new IgnoredEvent("PaymentCaptured"));
    }

    @Test
    void missingHeaderOrBrokenJsonFails() {
        assertThatThrownBy(() -> deserializer.deserialize(Topics.BOOKINGS, new RecordHeaders(), "{}".getBytes()))
                .isInstanceOf(SerializationException.class);
        assertThatThrownBy(() -> deserializer.deserialize(Topics.BOOKINGS, type("BookingRequested"), "{".getBytes()))
                .isInstanceOf(SerializationException.class);
    }
}
