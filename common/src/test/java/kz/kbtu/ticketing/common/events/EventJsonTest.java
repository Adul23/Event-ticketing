package kz.kbtu.ticketing.common.events;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.databind.json.JsonMapper;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/** The JSON contract: what one service writes the other must read back unchanged. */
class EventJsonTest {

    private final ObjectMapper mapper = JsonMapper.builder()
            .findAndAddModules()
            .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS)
            .disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
            .build();

    @Test
    void bookingRequestedRoundTrip() throws Exception {
        BookingRequested sent = BookingRequested.of(UUID.randomUUID(), 1L, List.of(3L, 4L), "customer-demo-id");

        String json = mapper.writeValueAsString(sent);

        assertThat(json).contains("\"messageId\"", "\"eventId\":1", "\"seatIds\":[3,4]", "\"buyerId\"");
        assertThat(mapper.readValue(json, BookingRequested.class)).isEqualTo(sent);
    }

    @Test
    void rejectionReasonIsSentAsItsName() throws Exception {
        SeatsRejected sent = SeatsRejected.of(UUID.randomUUID(), RejectionReason.NOT_AVAILABLE);

        String json = mapper.writeValueAsString(sent);

        assertThat(json).contains("\"reason\":\"NOT_AVAILABLE\"");
        assertThat(mapper.readValue(json, SeatsRejected.class)).isEqualTo(sent);
    }

    @Test
    void unknownFieldsAreIgnoredSoProducersCanAddFields() throws Exception {
        String json = """
                {"messageId":"%s","bookingId":"%s","seatIds":[1],"reason":"SEATS_REJECTED",
                 "occurredAt":"2026-12-01T10:00:00Z","schemaVersion":1,"addedLater":"x"}
                """.formatted(UUID.randomUUID(), UUID.randomUUID());

        BookingCancelled read = mapper.readValue(json, BookingCancelled.class);

        assertThat(read.reason()).isEqualTo(CancellationReason.SEATS_REJECTED);
        assertThat(read.reason().releasesSeats()).isFalse();
        assertThat(read.buyerEmail()).isNull();
    }

    @Test
    void typeHeaderIsResolvedBySimpleName() {
        assertThat(EventTypes.resolve("kz.kbtu.ticketing.common.events.SeatsHeld")).contains(SeatsHeld.class);
        assertThat(EventTypes.resolve("kz.kbtu.ticketing.booking.events.BookingRequested"))
                .contains(BookingRequested.class);
        assertThat(EventTypes.resolve("PaymentCaptured")).isEmpty();
        assertThat(EventTypes.resolve(null)).isEmpty();
    }
}
