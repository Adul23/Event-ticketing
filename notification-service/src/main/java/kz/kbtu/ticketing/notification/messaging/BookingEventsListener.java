package kz.kbtu.ticketing.notification.messaging;

import kz.kbtu.ticketing.notification.application.BookingEventHandler;
import kz.kbtu.ticketing.notification.events.BookingCancelled;
import kz.kbtu.ticketing.notification.events.BookingConfirmed;
import kz.kbtu.ticketing.notification.events.IgnoredEvent;
import kz.kbtu.ticketing.notification.events.Topics;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.common.header.Header;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;

@Component
public class BookingEventsListener {

    private static final Logger log = LoggerFactory.getLogger(BookingEventsListener.class);
    static final String CORRELATION_HEADER = "X-Correlation-Id";

    private final BookingEventHandler handler;

    public BookingEventsListener(BookingEventHandler handler) {
        this.handler = handler;
    }

    @KafkaListener(id = "notification-bookings", topics = Topics.BOOKINGS,
            groupId = "${spring.kafka.consumer.group-id}", concurrency = "3")
    public void on(ConsumerRecord<String, Object> record) {
        MDC.put("correlationId", correlationId(record));
        try {
            switch (record.value()) {
                case BookingConfirmed event -> handler.onConfirmed(event);
                case BookingCancelled event -> handler.onCancelled(event);
                case IgnoredEvent event -> log.debug("Skipping {} for booking {}", event.type(), record.key());
                case null -> log.debug("Skipping tombstone for booking {}", record.key());
                default -> log.warn("Unexpected value {} for booking {}", record.value().getClass(), record.key());
            }
        } finally {
            MDC.remove("correlationId");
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
