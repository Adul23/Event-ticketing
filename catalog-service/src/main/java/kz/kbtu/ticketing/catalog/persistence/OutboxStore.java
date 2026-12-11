package kz.kbtu.ticketing.catalog.persistence;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import kz.kbtu.ticketing.common.events.EventTypes;
import kz.kbtu.ticketing.common.events.IntegrationEvent;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;

/**
 * Transactional outbox. The seat change and the outgoing message are written in ONE database
 * transaction; OutboxRelay sends the row to Kafka afterwards. Without it a crash between
 * "commit" and "send" would lose the SeatsHeld/SeatsRejected answer, and the booking would stay
 * PENDING forever (the BookingRequested is already marked processed, so it is never retried).
 */
@Component
public class OutboxStore {

    private final JdbcClient jdbc;
    private final ObjectMapper mapper;

    public OutboxStore(JdbcClient jdbc, ObjectMapper mapper) {
        this.jdbc = jdbc;
        this.mapper = mapper;
    }

    /** Call inside the business transaction. The Kafka key is the bookingId. */
    public void add(String topic, IntegrationEvent event) {
        String payload;
        try {
            payload = mapper.writeValueAsString(event);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Cannot serialize " + event.getClass().getSimpleName(), e);
        }
        jdbc.sql("""
                        INSERT INTO outbox_messages (topic, message_key, message_type, payload, created_at)
                        VALUES (:topic, :key, :type, :payload, :createdAt)
                        """)
                .param("topic", topic)
                .param("key", event.bookingId().toString())
                .param("type", EventTypes.typeHeaderOf(event))
                .param("payload", payload)
                .param("createdAt", Timestamp.from(event.occurredAt()))
                .update();
    }

    /** Oldest unsent rows, locked; SKIP LOCKED lets a second instance take the next rows instead of waiting. */
    public List<OutboxMessage> lockUnpublished(int limit) {
        return jdbc.sql("""
                        SELECT id, topic, message_key, message_type, payload
                        FROM outbox_messages
                        WHERE published_at IS NULL
                        ORDER BY id
                        LIMIT :limit
                        FOR UPDATE SKIP LOCKED
                        """)
                .param("limit", limit)
                .query((rs, n) -> new OutboxMessage(rs.getLong("id"), rs.getString("topic"),
                        rs.getString("message_key"), rs.getString("message_type"), rs.getString("payload")))
                .list();
    }

    public void markPublished(List<Long> ids, Instant at) {
        if (ids.isEmpty()) {
            return;
        }
        jdbc.sql("UPDATE outbox_messages SET published_at = :at WHERE id IN (:ids)")
                .param("at", Timestamp.from(at))
                .param("ids", ids)
                .update();
    }

    public int deletePublishedBefore(Instant before) {
        return jdbc.sql("DELETE FROM outbox_messages WHERE published_at < :before")
                .param("before", Timestamp.from(before))
                .update();
    }

    public record OutboxMessage(long id, String topic, String key, String type, String payload) {
    }
}
