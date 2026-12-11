package kz.kbtu.ticketing.catalog.persistence;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

import java.util.UUID;

/** Idempotent consumer: remembers the messageId of every Kafka message already handled. */
@Component
public class ProcessedEventStore {

    private final JdbcClient jdbc;

    public ProcessedEventStore(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /**
     * @return true the first time this messageId is seen, false for a duplicate.
     * Must run in the same transaction as the seat change, so both commit or both roll back.
     */
    public boolean markProcessed(UUID messageId, String messageType) {
        int inserted = jdbc.sql("""
                        INSERT INTO processed_events (message_id, message_type)
                        VALUES (:messageId, :messageType)
                        ON CONFLICT (message_id) DO NOTHING
                        """)
                .param("messageId", messageId)
                .param("messageType", messageType)
                .update();
        return inserted == 1;
    }
}
