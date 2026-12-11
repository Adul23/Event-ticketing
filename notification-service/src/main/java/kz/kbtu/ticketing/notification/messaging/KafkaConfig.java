package kz.kbtu.ticketing.notification.messaging;

import kz.kbtu.ticketing.notification.application.InvalidEventException;
import kz.kbtu.ticketing.notification.events.Topics;
import org.apache.kafka.clients.admin.NewTopic;
import org.apache.kafka.common.serialization.ByteArraySerializer;
import org.apache.kafka.common.serialization.StringSerializer;
import org.springframework.boot.autoconfigure.kafka.KafkaProperties;
import org.springframework.boot.ssl.SslBundles;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;
import org.springframework.kafka.core.DefaultKafkaProducerFactory;
import org.springframework.kafka.core.KafkaOperations;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.listener.DeadLetterPublishingRecoverer;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.kafka.support.serializer.JsonSerializer;
import org.springframework.util.backoff.FixedBackOff;

import java.util.LinkedHashMap;
import java.util.Map;

@Configuration
public class KafkaConfig {

    @Bean
    NewTopic bookingsTopic() {
        return TopicBuilder.name(Topics.BOOKINGS).partitions(3).replicas(1).build();
    }

    @Bean
    NewTopic bookingsDeadLetterTopic() {
        return TopicBuilder.name(Topics.BOOKINGS_DLT).partitions(3).replicas(1).build();
    }

    @Bean
    DefaultErrorHandler kafkaErrorHandler(KafkaProperties kafkaProperties, SslBundles sslBundles) {
        Map<String, Object> producerConfig = kafkaProperties.buildProducerProperties(sslBundles);

        KafkaTemplate<String, byte[]> bytes = new KafkaTemplate<>(
                new DefaultKafkaProducerFactory<>(producerConfig, new StringSerializer(), new ByteArraySerializer()));
        KafkaTemplate<String, Object> json = new KafkaTemplate<>(
                new DefaultKafkaProducerFactory<>(producerConfig, new StringSerializer(), new JsonSerializer<>()));

        Map<Class<?>, KafkaOperations<?, ?>> templates = new LinkedHashMap<>();
        templates.put(byte[].class, bytes);
        templates.put(Object.class, json);

        DeadLetterPublishingRecoverer recoverer = new DeadLetterPublishingRecoverer(templates);
        DefaultErrorHandler handler = new DefaultErrorHandler(recoverer, new FixedBackOff(1000L, 2));
        handler.addNotRetryableExceptions(InvalidEventException.class);
        return handler;
    }
}
