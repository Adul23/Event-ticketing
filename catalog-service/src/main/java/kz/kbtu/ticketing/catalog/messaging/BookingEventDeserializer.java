package kz.kbtu.ticketing.catalog.messaging;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.json.JsonMapper;
import kz.kbtu.ticketing.common.events.EventTypes;
import kz.kbtu.ticketing.common.events.Topics;
import org.apache.kafka.common.errors.SerializationException;
import org.apache.kafka.common.header.Header;
import org.apache.kafka.common.header.Headers;
import org.apache.kafka.common.serialization.Deserializer;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

/**
 * Reads bookings.events: the __TypeId__ header picks the record from common's EventTypes (by simple name,
 * so it does not matter which package the producer's class lives in). Unknown types become IgnoredEvent.
 * Wrapped in ErrorHandlingDeserializer (application.yml): broken JSON goes to the DLT instead of looping.
 */
public class BookingEventDeserializer implements Deserializer<Object> {

    private final ObjectMapper mapper = JsonMapper.builder()
            .findAndAddModules()
            .disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
            .build();

    @Override
    public Object deserialize(String topic, byte[] data) {
        throw new SerializationException(topic + " needs the " + Topics.TYPE_HEADER + " header");
    }

    @Override
    public Object deserialize(String topic, Headers headers, byte[] data) {
        if (data == null) {
            return null;
        }
        String type = typeHeader(headers);
        var target = EventTypes.resolve(type);
        if (target.isEmpty()) {
            return new IgnoredEvent(type);
        }
        try {
            return mapper.readValue(data, target.get());
        } catch (IOException e) {
            throw new SerializationException("Cannot read " + type + " from " + topic, e);
        }
    }

    private static String typeHeader(Headers headers) {
        Header header = headers == null ? null : headers.lastHeader(Topics.TYPE_HEADER);
        if (header == null || header.value() == null) {
            throw new SerializationException("Missing " + Topics.TYPE_HEADER + " header");
        }
        return new String(header.value(), StandardCharsets.UTF_8);
    }
}
