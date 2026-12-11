package kz.kbtu.ticketing.catalog.persistence;

import kz.kbtu.ticketing.catalog.domain.Event;
import kz.kbtu.ticketing.catalog.domain.EventStatus;
import org.springframework.data.jpa.domain.Specification;

import java.time.Instant;

/** Filters of GET /api/v1/events. Each one returns null (= no filter) for a null argument. */
public final class EventSpecs {

    private EventSpecs() {
    }

    public static Specification<Event> hasStatus(EventStatus status) {
        return (root, query, cb) -> status == null ? null : cb.equal(root.get("status"), status);
    }

    public static Specification<Event> ownedBy(String organizerId) {
        return (root, query, cb) -> organizerId == null ? null : cb.equal(root.get("organizerId"), organizerId);
    }

    public static Specification<Event> startsFrom(Instant from) {
        return (root, query, cb) -> from == null ? null : cb.greaterThanOrEqualTo(root.get("startsAt"), from);
    }

    public static Specification<Event> startsBefore(Instant to) {
        return (root, query, cb) -> to == null ? null : cb.lessThan(root.get("startsAt"), to);
    }

    public static Specification<Event> titleContains(String text) {
        if (text == null || text.isBlank()) {
            return (root, query, cb) -> null;
        }
        String pattern = "%" + text.trim().toLowerCase()
                .replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_") + "%";
        return (root, query, cb) -> cb.like(cb.lower(root.get("title")), pattern, '\\');
    }
}
