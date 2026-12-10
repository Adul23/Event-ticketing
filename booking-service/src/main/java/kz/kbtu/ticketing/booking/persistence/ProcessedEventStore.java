package kz.kbtu.ticketing.booking.persistence;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

import java.util.UUID;

/** Idempotent consumer (week 11): remembers which Kafka events were already handled. */
@Component
public class ProcessedEventStore {

    private final JdbcClient jdbc;

    public ProcessedEventStore(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /**
     * @return true the first time we see this eventId, false for a duplicate.
     * Must run in the same transaction as the business change, so both commit or both roll back.
     */
    public boolean markProcessed(UUID eventId, String eventType) {
        int inserted = jdbc.sql("""
                        INSERT INTO processed_events (event_id, event_type)
                        VALUES (:eventId, :eventType)
                        ON CONFLICT (event_id) DO NOTHING
                        """)
                .param("eventId", eventId)
                .param("eventType", eventType)
                .update();
        return inserted == 1;
    }
}
