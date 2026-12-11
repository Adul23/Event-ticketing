package kz.kbtu.ticketing.catalog.messaging;

import kz.kbtu.ticketing.catalog.config.OutboxProperties;
import kz.kbtu.ticketing.catalog.persistence.OutboxStore;
import kz.kbtu.ticketing.catalog.persistence.OutboxStore.OutboxMessage;
import kz.kbtu.ticketing.common.events.Topics;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

/**
 * Sends outbox rows to Kafka in id order and marks them published. At-least-once: if the app dies after
 * the send but before the commit, the row is sent again, and Booking drops the duplicate by messageId.
 * Stops at the first failed send, so later rows never overtake an earlier one.
 */
@Component
public class OutboxRelay {

    private static final Logger log = LoggerFactory.getLogger(OutboxRelay.class);

    private final OutboxStore outbox;
    private final KafkaTemplate<String, String> kafka;
    private final TransactionTemplate transaction;
    private final OutboxProperties properties;
    private final Clock clock;

    public OutboxRelay(OutboxStore outbox, KafkaTemplate<String, String> kafka, TransactionTemplate transaction,
                       OutboxProperties properties, Clock clock) {
        this.outbox = outbox;
        this.kafka = kafka;
        this.transaction = transaction;
        this.properties = properties;
        this.clock = clock;
    }

    @Scheduled(fixedDelayString = "${app.outbox.poll-interval-ms}")
    public void relay() {
        Integer sent;
        do {
            sent = transaction.execute(status -> relayBatch());
        } while (sent != null && sent == properties.batchSize());
    }

    /** @return how many rows were sent */
    int relayBatch() {
        List<OutboxMessage> batch = outbox.lockUnpublished(properties.batchSize());
        List<Long> published = new ArrayList<>(batch.size());
        for (OutboxMessage message : batch) {
            try {
                send(message);
                published.add(message.id());
            } catch (Exception e) {
                log.warn("Outbox message {} not sent, will retry: {}", message.id(), e.toString());
                break;
            }
        }
        outbox.markPublished(published, clock.instant());
        return published.size() == batch.size() ? published.size() : -1;
    }

    private void send(OutboxMessage message) throws Exception {
        ProducerRecord<String, String> record = new ProducerRecord<>(message.topic(), message.key(), message.payload());
        record.headers().add(Topics.TYPE_HEADER, message.type().getBytes(StandardCharsets.UTF_8));
        kafka.send(record).get(properties.sendTimeout().toMillis(), TimeUnit.MILLISECONDS);
    }

    /** Published rows are only kept for debugging. */
    @Scheduled(cron = "${app.outbox.cleanup-cron}")
    public void cleanUp() {
        int deleted = outbox.deletePublishedBefore(clock.instant().minus(properties.retention()));
        if (deleted > 0) {
            log.info("Deleted {} published outbox messages", deleted);
        }
    }
}
