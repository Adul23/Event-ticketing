package kz.kbtu.ticketing.notification;

import kz.kbtu.ticketing.common.events.BookingCancelled;
import kz.kbtu.ticketing.common.events.BookingConfirmed;
import kz.kbtu.ticketing.common.events.CancellationReason;
import kz.kbtu.ticketing.common.events.Topics;
import kz.kbtu.ticketing.notification.domain.DeliveryOutcome;
import kz.kbtu.ticketing.notification.domain.Notification;
import kz.kbtu.ticketing.notification.domain.NotificationStatus;
import kz.kbtu.ticketing.notification.domain.NotificationType;
import kz.kbtu.ticketing.notification.persistence.NotificationRepository;
import kz.kbtu.ticketing.notification.support.AbstractIntegrationTest;
import io.micrometer.core.instrument.MeterRegistry;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.consumer.KafkaConsumer;
import org.apache.kafka.clients.producer.ProducerConfig;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.apache.kafka.common.serialization.ByteArrayDeserializer;
import org.apache.kafka.common.serialization.ByteArraySerializer;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.apache.kafka.common.serialization.StringSerializer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.kafka.core.DefaultKafkaProducerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.serializer.JsonSerializer;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

class NotificationFlowIT extends AbstractIntegrationTest {

    private static final Duration WAIT = Duration.ofSeconds(30);
    private static final String BOOKING_PACKAGE = "kz.kbtu.ticketing.booking.events.";

    private static KafkaTemplate<String, Object> json;
    private static KafkaTemplate<String, byte[]> raw;

    @Autowired
    NotificationRepository notifications;
    @Autowired
    MeterRegistry meterRegistry;

    @BeforeAll
    static void producers() {
        Map<String, Object> config = Map.of(ProducerConfig.BOOTSTRAP_SERVERS_CONFIG, KAFKA.getBootstrapServers());
        JsonSerializer<Object> serializer = new JsonSerializer<>();
        serializer.setAddTypeInfo(false);
        json = new KafkaTemplate<>(new DefaultKafkaProducerFactory<>(config, new StringSerializer(), serializer));
        raw = new KafkaTemplate<>(new DefaultKafkaProducerFactory<>(config, new StringSerializer(),
                new ByteArraySerializer()));
    }

    @AfterAll
    static void closeProducers() {
        json.destroy();
        raw.destroy();
    }

    private static void publish(UUID bookingId, String type, Object event) {
        var record = new ProducerRecord<String, Object>(Topics.BOOKINGS, bookingId.toString(), event);
        record.headers().add("__TypeId__", (BOOKING_PACKAGE + type).getBytes(StandardCharsets.UTF_8));
        json.send(record).join();
    }

    private static BookingConfirmed confirmed(UUID messageId, UUID bookingId, String email, Instant startsAt) {
        return new BookingConfirmed(messageId, bookingId, "buyer-it", email,
                1L, "Rock Night", startsAt, List.of(1L, 2L), new BigDecimal("30000.00"), "KZT", Instant.now(), 1);
    }

    private Optional<Notification> find(UUID bookingId, NotificationType type) {
        return notifications.findByBookingIdAndType(bookingId, type)
                .flatMap(n -> notifications.findWithDeliveriesById(n.getId()));
    }

    private NotificationStatus statusOf(UUID bookingId, NotificationType type) {
        return find(bookingId, type).map(Notification::getStatus).orElse(null);
    }

    @Test
    void confirmedDuplicateAndCancelledBooking() {
        UUID bookingId = UUID.randomUUID();
        UUID messageId = UUID.randomUUID();
        BookingConfirmed event = confirmed(messageId, bookingId, "buyer@demo.test", Instant.now().plus(Duration.ofDays(10)));

        publish(bookingId, "BookingConfirmed", event);

        await().atMost(WAIT).untilAsserted(() -> {
            assertThat(statusOf(bookingId, NotificationType.BOOKING_CONFIRMED)).isEqualTo(NotificationStatus.SENT);
            assertThat(statusOf(bookingId, NotificationType.REMINDER)).isEqualTo(NotificationStatus.PENDING);
        });

        publish(bookingId, "BookingConfirmed", event);
        publish(bookingId, "BookingCancelled", new BookingCancelled(UUID.randomUUID(), bookingId,
                "buyer-it", "buyer@demo.test", 1L, "Rock Night", event.startsAt(), List.of(1L, 2L),
                new BigDecimal("30000.00"), "KZT", CancellationReason.CUSTOMER_CANCELLED, Instant.now(), 1));

        await().atMost(WAIT).untilAsserted(() -> {
            assertThat(statusOf(bookingId, NotificationType.REMINDER)).isEqualTo(NotificationStatus.CANCELLED);
            assertThat(statusOf(bookingId, NotificationType.BOOKING_CANCELLED)).isEqualTo(NotificationStatus.SENT);
        });
        assertThat(find(bookingId, NotificationType.BOOKING_CONFIRMED).orElseThrow().attempts()).isEqualTo(1);
        assertThat(notifications.findAll().stream().filter(n -> n.getBookingId().equals(bookingId)).count())
                .isEqualTo(3);
    }

    @Test
    void failingRecipientEndsFailedAfterThreeAttempts() {
        UUID bookingId = UUID.randomUUID();
        double failedBefore = meterRegistry.get("notifications.failed").tag("type", "BOOKING_CONFIRMED")
                .counter().count();

        publish(bookingId, "BookingConfirmed",
                confirmed(UUID.randomUUID(), bookingId, "buyer@fail.test", Instant.now().plus(Duration.ofHours(2))));

        await().atMost(WAIT).untilAsserted(() ->
                assertThat(statusOf(bookingId, NotificationType.BOOKING_CONFIRMED)).isEqualTo(NotificationStatus.FAILED));

        Notification failed = find(bookingId, NotificationType.BOOKING_CONFIRMED).orElseThrow();
        assertThat(failed.getDeliveries()).hasSize(Notification.MAX_ATTEMPTS)
                .allMatch(d -> d.getOutcome() == DeliveryOutcome.FAILURE);
        assertThat(find(bookingId, NotificationType.REMINDER)).isEmpty();
        assertThat(meterRegistry.get("notifications.failed").tag("type", "BOOKING_CONFIRMED").counter().count())
                .isEqualTo(failedBefore + 1);
    }

    @Test
    void brokenAndInvalidMessagesGoToTheDeadLetterTopicAndOthersAreIgnored() {
        UUID broken = UUID.randomUUID();
        UUID invalid = UUID.randomUUID();
        UUID requested = UUID.randomUUID();

        var record = new ProducerRecord<String, byte[]>(Topics.BOOKINGS, broken.toString(),
                "this is not json".getBytes(StandardCharsets.UTF_8));
        record.headers().add("__TypeId__", (BOOKING_PACKAGE + "BookingConfirmed").getBytes(StandardCharsets.UTF_8));
        raw.send(record).join();

        publish(invalid, "BookingConfirmed", new BookingConfirmed(UUID.randomUUID(), invalid,
                null, null, 1L, "Rock Night", Instant.now(), List.of(), null, null, Instant.now(), 1));

        publish(requested, "BookingRequested", Map.of("bookingId", requested.toString()));

        List<String> dltKeys = readDeadLetterKeys(List.of(broken.toString(), invalid.toString()));
        assertThat(dltKeys).contains(broken.toString(), invalid.toString()).doesNotContain(requested.toString());
        assertThat(notifications.findAll()).noneMatch(n -> n.getBookingId().equals(invalid)
                || n.getBookingId().equals(requested));
    }

    private static List<String> readDeadLetterKeys(List<String> expected) {
        Map<String, Object> config = Map.of(
                ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG, KAFKA.getBootstrapServers(),
                ConsumerConfig.GROUP_ID_CONFIG, "dlt-reader-" + UUID.randomUUID(),
                ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "earliest");
        try (var consumer = new KafkaConsumer<>(config, new StringDeserializer(), new ByteArrayDeserializer())) {
            consumer.subscribe(List.of(Topics.BOOKINGS_DLT));
            var keys = new java.util.ArrayList<String>();
            Instant deadline = Instant.now().plus(WAIT);
            while (Instant.now().isBefore(deadline) && !keys.containsAll(expected)) {
                for (ConsumerRecord<String, byte[]> r : consumer.poll(Duration.ofMillis(500))) {
                    keys.add(r.key());
                }
            }
            return keys;
        }
    }
}
