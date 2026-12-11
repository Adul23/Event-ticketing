package kz.kbtu.ticketing.notification.messaging;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.json.JsonMapper;
import kz.kbtu.ticketing.notification.events.BookingCancelled;
import kz.kbtu.ticketing.notification.events.BookingConfirmed;
import kz.kbtu.ticketing.notification.events.IgnoredEvent;
import org.apache.kafka.common.errors.SerializationException;
import org.apache.kafka.common.header.Header;
import org.apache.kafka.common.header.Headers;
import org.apache.kafka.common.serialization.Deserializer;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

public class BookingEventDeserializer implements Deserializer<Object> {

    public static final String TYPE_HEADER = "__TypeId__";

    private final ObjectMapper mapper = JsonMapper.builder()
            .findAndAddModules()
            .disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
            .build();

    @Override
    public Object deserialize(String topic, byte[] data) {
        throw new SerializationException("bookings.events needs the " + TYPE_HEADER + " header");
    }

    @Override
    public Object deserialize(String topic, Headers headers, byte[] data) {
        if (data == null) {
            return null;
        }
        String type = simpleTypeName(headers);
        Class<?> target = switch (type) {
            case "BookingConfirmed" -> BookingConfirmed.class;
            case "BookingCancelled" -> BookingCancelled.class;
            default -> null;
        };
        if (target == null) {
            return new IgnoredEvent(type);
        }
        try {
            return mapper.readValue(data, target);
        } catch (IOException e) {
            throw new SerializationException("Cannot read " + type + " from " + topic, e);
        }
    }

    private static String simpleTypeName(Headers headers) {
        Header header = headers == null ? null : headers.lastHeader(TYPE_HEADER);
        if (header == null || header.value() == null) {
            throw new SerializationException("Missing " + TYPE_HEADER + " header");
        }
        String fullName = new String(header.value(), StandardCharsets.UTF_8);
        return fullName.substring(fullName.lastIndexOf('.') + 1);
    }
}
