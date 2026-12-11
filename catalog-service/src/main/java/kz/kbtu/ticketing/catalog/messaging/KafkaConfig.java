package kz.kbtu.ticketing.catalog.messaging;

import kz.kbtu.ticketing.common.events.Topics;
import org.apache.kafka.clients.admin.NewTopic;
import org.apache.kafka.common.TopicPartition;
import org.apache.kafka.common.serialization.ByteArraySerializer;
import org.apache.kafka.common.serialization.StringSerializer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;
import org.springframework.kafka.core.DefaultKafkaProducerFactory;
import org.springframework.kafka.core.KafkaOperations;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.core.ProducerFactory;
import org.springframework.kafka.listener.DeadLetterPublishingRecoverer;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.kafka.support.serializer.JsonSerializer;
import org.springframework.util.backoff.FixedBackOff;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Topics (3 partitions, same as the other services) and the error handler: 2 retries 1 s apart,
 * then the record goes to {topic}.DLT on the same partition. InvalidEventException is not retried.
 */
@Configuration
public class KafkaConfig {

    @Bean
    NewTopic seatsTopic() {
        return TopicBuilder.name(Topics.SEATS).partitions(3).replicas(1).build();
    }

    @Bean
    NewTopic seatsDeadLetterTopic() {
        return TopicBuilder.name(Topics.SEATS_DLT).partitions(3).replicas(1).build();
    }

    @Bean
    NewTopic bookingsTopic() {
        return TopicBuilder.name(Topics.BOOKINGS).partitions(3).replicas(1).build();
    }

    @Bean
    NewTopic bookingsDeadLetterTopic() {
        return TopicBuilder.name(Topics.BOOKINGS_DLT).partitions(3).replicas(1).build();
    }

    @Bean
    DefaultErrorHandler kafkaErrorHandler(ProducerFactory<?, ?> bootProducerFactory) {
        Map<String, Object> producerConfig = new HashMap<>(bootProducerFactory.getConfigurationProperties());

        // A record that failed deserialization is still raw bytes; a record that failed in the listener is a record.
        KafkaTemplate<String, byte[]> bytes = new KafkaTemplate<>(
                new DefaultKafkaProducerFactory<>(producerConfig, new StringSerializer(), new ByteArraySerializer()));
        KafkaTemplate<String, Object> json = new KafkaTemplate<>(
                new DefaultKafkaProducerFactory<>(producerConfig, new StringSerializer(), new JsonSerializer<>()));

        Map<Class<?>, KafkaOperations<?, ?>> templates = new LinkedHashMap<>();
        templates.put(byte[].class, bytes);
        templates.put(Object.class, json);

        DeadLetterPublishingRecoverer recoverer = new DeadLetterPublishingRecoverer(templates,
                (record, exception) -> new TopicPartition(record.topic() + Topics.DLT_SUFFIX, record.partition()));
        DefaultErrorHandler handler = new DefaultErrorHandler(recoverer, new FixedBackOff(1000L, 2));
        handler.addNotRetryableExceptions(InvalidEventException.class);
        return handler;
    }
}
