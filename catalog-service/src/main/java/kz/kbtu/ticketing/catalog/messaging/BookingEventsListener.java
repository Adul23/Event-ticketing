package kz.kbtu.ticketing.catalog.messaging;

import kz.kbtu.ticketing.catalog.application.SeatInventoryService;
import kz.kbtu.ticketing.common.events.BookingCancelled;
import kz.kbtu.ticketing.common.events.BookingConfirmed;
import kz.kbtu.ticketing.common.events.BookingRequested;
import kz.kbtu.ticketing.common.events.IntegrationEvent;
import kz.kbtu.ticketing.common.events.Topics;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.common.header.Header;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;

/** bookings.events, consumer group catalog-service. Key = bookingId, so one booking's messages arrive in order. */
@Component
public class BookingEventsListener {

    private static final Logger log = LoggerFactory.getLogger(BookingEventsListener.class);
    static final String CORRELATION_HEADER = "X-Correlation-Id";

    private final SeatInventoryService inventory;

    public BookingEventsListener(SeatInventoryService inventory) {
        this.inventory = inventory;
    }

    @KafkaListener(id = "catalog-bookings", topics = Topics.BOOKINGS,
            groupId = "${spring.kafka.consumer.group-id}", concurrency = "3")
    public void on(ConsumerRecord<String, Object> record) {
        MDC.put("correlationId", correlationId(record));
        try {
            switch (record.value()) {
                case BookingRequested event -> {
                    requireIds(event);
                    inventory.onBookingRequested(event);
                }
                case BookingConfirmed event -> {
                    requireIds(event);
                    inventory.onBookingConfirmed(event);
                }
                case BookingCancelled event -> {
                    requireIds(event);
                    if (event.reason() == null) {
                        throw new InvalidEventException("BookingCancelled " + event.messageId() + " has no reason");
                    }
                    inventory.onBookingCancelled(event);
                }
                case IgnoredEvent event -> log.debug("Skipping {} for booking {}", event.type(), record.key());
                case null -> log.debug("Skipping tombstone for booking {}", record.key());
                default -> log.warn("Unexpected value {} for booking {}", record.value().getClass(), record.key());
            }
        } finally {
            MDC.remove("correlationId");
        }
    }

    private static void requireIds(IntegrationEvent event) {
        if (event.messageId() == null || event.bookingId() == null) {
            throw new InvalidEventException(event.getClass().getSimpleName() + " without messageId or bookingId");
        }
    }

    private static String correlationId(ConsumerRecord<String, Object> record) {
        Header header = record.headers().lastHeader(CORRELATION_HEADER);
        if (header != null && header.value() != null) {
            return new String(header.value(), StandardCharsets.UTF_8);
        }
        return "booking-" + record.key();
    }
}
