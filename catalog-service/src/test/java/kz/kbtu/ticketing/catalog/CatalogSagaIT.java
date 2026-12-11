package kz.kbtu.ticketing.catalog;

import com.fasterxml.jackson.databind.ObjectMapper;
import kz.kbtu.ticketing.catalog.application.Actor;
import kz.kbtu.ticketing.catalog.application.EventService;
import kz.kbtu.ticketing.catalog.application.NewEvent;
import kz.kbtu.ticketing.catalog.domain.Event;
import kz.kbtu.ticketing.catalog.domain.EventStatus;
import kz.kbtu.ticketing.catalog.domain.SeatStatus;
import kz.kbtu.ticketing.catalog.persistence.SeatRepository;
import kz.kbtu.ticketing.catalog.support.AbstractIntegrationTest;
import kz.kbtu.ticketing.common.events.BookingCancelled;
import kz.kbtu.ticketing.common.events.BookingConfirmed;
import kz.kbtu.ticketing.common.events.BookingRequested;
import kz.kbtu.ticketing.common.events.CancellationReason;
import kz.kbtu.ticketing.common.events.EventTypes;
import kz.kbtu.ticketing.common.events.IntegrationEvent;
import kz.kbtu.ticketing.common.events.RejectionReason;
import kz.kbtu.ticketing.common.events.SeatsHeld;
import kz.kbtu.ticketing.common.events.SeatsRejected;
import kz.kbtu.ticketing.common.events.Topics;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.consumer.KafkaConsumer;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.kafka.core.KafkaTemplate;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

/** The whole catalog side of the saga over real Kafka and PostgreSQL. */
class CatalogSagaIT extends AbstractIntegrationTest {

    private static final Actor ADMIN = new Actor("admin-demo-id", false, true);

    @Autowired
    KafkaTemplate<String, String> kafka;
    @Autowired
    ObjectMapper mapper;
    @Autowired
    EventService events;
    @Autowired
    SeatRepository seats;

    private KafkaConsumer<String, String> answers;
    private Event event;

    @BeforeEach
    void setUp() {
        answers = new KafkaConsumer<>(Map.of(
                ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG, KAFKA.getBootstrapServers(),
                ConsumerConfig.GROUP_ID_CONFIG, "it-" + UUID.randomUUID(),
                ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "earliest"),
                new StringDeserializer(), new StringDeserializer());
        answers.subscribe(List.of(Topics.SEATS));

        event = events.create(ADMIN, new NewEvent("IT concert", null, "Hall",
                Instant.now().plus(30, ChronoUnit.DAYS), "KZT",
                List.of(new Event.NewSeat("A-1", new BigDecimal("100.00")),
                        new Event.NewSeat("A-2", new BigDecimal("100.00")))));
        events.changeStatus(event.getId(), EventStatus.ON_SALE, ADMIN);
    }

    @AfterEach
    void tearDown() {
        answers.close();
    }

    @Test
    void holdConfirmCancelAndRejection() throws Exception {
        List<Long> seatIds = event.getSeats().stream().map(s -> s.getId()).toList();
        UUID first = UUID.randomUUID();

        BookingRequested request = BookingRequested.of(first, event.getId(), seatIds, "customer-demo-id");
        send(request);
        send(request);                                                  // redelivery: must be ignored
        SeatsHeld held = (SeatsHeld) awaitAnswer(first);
        assertThat(held.seatIds()).containsExactlyElementsOf(seatIds);
        assertSeats(seatIds, SeatStatus.HELD);

        UUID second = UUID.randomUUID();
        send(BookingRequested.of(second, event.getId(), seatIds.subList(0, 1), "someone-else"));
        assertThat(((SeatsRejected) awaitAnswer(second)).reason()).isEqualTo(RejectionReason.NOT_AVAILABLE);

        send(new BookingConfirmed(UUID.randomUUID(), first, "customer-demo-id", null, event.getId(), null, null,
                seatIds, null, null, Instant.now(), 1));
        await().atMost(Duration.ofSeconds(10)).untilAsserted(() -> assertSeats(seatIds, SeatStatus.SOLD));

        send(new BookingCancelled(UUID.randomUUID(), first, "customer-demo-id", null, event.getId(), null, null,
                seatIds, null, null, CancellationReason.CUSTOMER_CANCELLED, Instant.now(), 1));
        await().atMost(Duration.ofSeconds(10)).untilAsserted(() -> assertSeats(seatIds, SeatStatus.AVAILABLE));
    }

    private void send(IntegrationEvent message) throws Exception {
        var record = new ProducerRecord<>(Topics.BOOKINGS, message.bookingId().toString(),
                mapper.writeValueAsString(message));
        record.headers().add(Topics.TYPE_HEADER, EventTypes.typeHeaderOf(message).getBytes(StandardCharsets.UTF_8));
        kafka.send(record).get();
    }

    private IntegrationEvent awaitAnswer(UUID bookingId) {
        IntegrationEvent[] found = new IntegrationEvent[1];
        await().atMost(Duration.ofSeconds(20)).until(() -> {
            for (ConsumerRecord<String, String> record : answers.poll(Duration.ofMillis(200))) {
                if (record.key().equals(bookingId.toString())) {
                    String type = new String(record.headers().lastHeader(Topics.TYPE_HEADER).value(),
                            StandardCharsets.UTF_8);
                    found[0] = mapper.readValue(record.value(), EventTypes.resolve(type).orElseThrow());
                }
            }
            return found[0] != null;
        });
        return found[0];
    }

    private void assertSeats(List<Long> ids, SeatStatus expected) {
        assertThat(seats.findAllById(ids)).hasSize(ids.size()).allMatch(s -> s.getStatus() == expected);
    }
}
