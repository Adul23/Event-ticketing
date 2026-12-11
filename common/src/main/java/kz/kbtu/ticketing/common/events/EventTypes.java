package kz.kbtu.ticketing.common.events;

import java.util.Map;
import java.util.Optional;

/**
 * Message type registry: the value of the {@code __TypeId__} header -> record class.
 * Matched by simple name, so a producer that still writes its own package name
 * (e.g. kz.kbtu.ticketing.booking.events.SeatsHeld) is understood too.
 */
public final class EventTypes {

    private static final Map<String, Class<? extends IntegrationEvent>> BY_NAME = Map.of(
            BookingRequested.class.getSimpleName(), BookingRequested.class,
            BookingConfirmed.class.getSimpleName(), BookingConfirmed.class,
            BookingCancelled.class.getSimpleName(), BookingCancelled.class,
            SeatsHeld.class.getSimpleName(), SeatsHeld.class,
            SeatsRejected.class.getSimpleName(), SeatsRejected.class);

    private EventTypes() {
    }

    /** @param typeHeader a simple or fully qualified class name */
    public static Optional<Class<? extends IntegrationEvent>> resolve(String typeHeader) {
        if (typeHeader == null || typeHeader.isBlank()) {
            return Optional.empty();
        }
        String simpleName = typeHeader.substring(typeHeader.lastIndexOf('.') + 1);
        return Optional.ofNullable(BY_NAME.get(simpleName));
    }

    /** The header value to write for this message: its fully qualified class name. */
    public static String typeHeaderOf(IntegrationEvent event) {
        return event.getClass().getName();
    }
}
