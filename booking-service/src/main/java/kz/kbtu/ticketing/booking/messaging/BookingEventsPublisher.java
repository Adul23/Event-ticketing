package kz.kbtu.ticketing.booking.messaging;

import kz.kbtu.ticketing.common.events.IntegrationEvent;
import kz.kbtu.ticketing.common.events.Topics;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Week 11: the services publish a Spring event inside their transaction; this sends it to Kafka
 * only AFTER the database commit, so Catalog never hears about a booking that was rolled back.
 * Key = bookingId: all messages of one booking land in one partition, in order.
 * JsonSerializer adds the __TypeId__ header (class name), which Catalog and Notification read.
 * Trade-off: if Kafka is down right after the commit the message is lost (the outbox bonus fixes that).
 */
@Component
public class BookingEventsPublisher {

    private static final Logger log = LoggerFactory.getLogger(BookingEventsPublisher.class);

    private final KafkaTemplate<String, Object> kafka;

    public BookingEventsPublisher(KafkaTemplate<String, Object> kafka) {
        this.kafka = kafka;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void publish(IntegrationEvent event) {
        kafka.send(Topics.BOOKINGS, event.bookingId().toString(), event)
                .whenComplete((result, error) -> {
                    if (error != null) {
                        log.error("Could not send {} for booking {}", event.getClass().getSimpleName(),
                                event.bookingId(), error);
                    }
                });
    }
}
