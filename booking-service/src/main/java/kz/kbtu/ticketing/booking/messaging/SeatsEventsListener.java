package kz.kbtu.ticketing.booking.messaging;

import kz.kbtu.ticketing.booking.application.BookingSagaService;
import kz.kbtu.ticketing.common.events.IntegrationEvent;
import kz.kbtu.ticketing.common.events.SeatsHeld;
import kz.kbtu.ticketing.common.events.SeatsRejected;
import kz.kbtu.ticketing.common.events.Topics;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

/**
 * seats.events, consumer group booking-service, 3 threads (one per partition).
 * No user on this thread: the saga runs as the system. Each saga method is one transaction
 * and skips duplicates through processed_events (Kafka delivers at least once).
 */
@Component
public class SeatsEventsListener {

    private static final Logger log = LoggerFactory.getLogger(SeatsEventsListener.class);

    private final BookingSagaService saga;

    public SeatsEventsListener(BookingSagaService saga) {
        this.saga = saga;
    }

    @KafkaListener(id = "booking-seats", topics = Topics.SEATS, groupId = "booking-service", concurrency = "3")
    public void on(ConsumerRecord<String, Object> record) {
        switch (record.value()) {
            case SeatsHeld event -> {
                requireIds(event);
                saga.onSeatsHeld(event);
            }
            case SeatsRejected event -> {
                requireIds(event);
                saga.onSeatsRejected(event);
            }
            case null -> log.debug("Skipping tombstone for booking {}", record.key());
            default -> throw new InvalidEventException(
                    "Unexpected message " + record.value().getClass().getSimpleName() + " on " + Topics.SEATS);
        }
    }

    private static void requireIds(IntegrationEvent event) {
        if (event.messageId() == null || event.bookingId() == null) {
            throw new InvalidEventException(event.getClass().getSimpleName() + " without messageId or bookingId");
        }
    }
}
