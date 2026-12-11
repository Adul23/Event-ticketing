package kz.kbtu.ticketing.notification.persistence;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

import java.util.UUID;

@Component
public class ProcessedEventStore {

    private final JdbcClient jdbc;

    public ProcessedEventStore(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    public boolean markProcessed(UUID messageId, String eventType) {
        int inserted = jdbc.sql("""
                        INSERT INTO processed_events (event_id, event_type)
                        VALUES (:messageId, :eventType)
                        ON CONFLICT (event_id) DO NOTHING
                        """)
                .param("messageId", messageId)
                .param("eventType", eventType)
                .update();
        return inserted == 1;
    }
}
