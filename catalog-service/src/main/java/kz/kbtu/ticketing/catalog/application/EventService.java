package kz.kbtu.ticketing.catalog.application;

import kz.kbtu.ticketing.catalog.domain.Event;
import kz.kbtu.ticketing.catalog.domain.EventStatus;
import kz.kbtu.ticketing.catalog.domain.SeatStatus;
import kz.kbtu.ticketing.catalog.persistence.EventRepository;
import kz.kbtu.ticketing.catalog.persistence.SeatRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import static kz.kbtu.ticketing.catalog.persistence.EventSpecs.hasStatus;
import static kz.kbtu.ticketing.catalog.persistence.EventSpecs.ownedBy;
import static kz.kbtu.ticketing.catalog.persistence.EventSpecs.startsBefore;
import static kz.kbtu.ticketing.catalog.persistence.EventSpecs.startsFrom;
import static kz.kbtu.ticketing.catalog.persistence.EventSpecs.titleContains;

/**
 * Catalog use cases from the REST API. Reading is public; a DRAFT is visible only to its organizer and
 * ADMIN (anyone else gets 404, so drafts do not leak). Seat states are changed only by the saga
 * (SeatInventoryService), never here.
 */
@Service
public class EventService {

    private final EventRepository events;
    private final SeatRepository seats;
    private final Clock clock;

    public EventService(EventRepository events, SeatRepository seats, Clock clock) {
        this.events = events;
        this.seats = seats;
        this.clock = clock;
    }

    /** status == null means ON_SALE: what a customer browses. */
    @Transactional(readOnly = true)
    public Page<EventSummary> search(Actor actor, EventStatus status, Instant from, Instant to, String text,
                                     Pageable pageable) {
        EventStatus wanted = status == null ? EventStatus.ON_SALE : status;
        String owner = null;
        if (wanted == EventStatus.DRAFT && !actor.admin()) {
            if (!actor.organizer()) {
                throw new AccessDeniedException("Only organizers and admins can list drafts");
            }
            owner = actor.id();                         // an organizer sees only their own drafts
        }
        Specification<Event> spec = Specification.allOf(
                hasStatus(wanted), ownedBy(owner), startsFrom(from), startsBefore(to), titleContains(text));
        Page<Event> page = events.findAll(spec, pageable);

        List<Long> ids = page.getContent().stream().map(Event::getId).toList();
        Map<Long, SeatRepository.Availability> availability = ids.isEmpty() ? Map.of()
                : seats.availability(ids, SeatStatus.AVAILABLE).stream()
                .collect(Collectors.toMap(SeatRepository.Availability::getEventId, Function.identity()));

        return page.map(event -> {
            SeatRepository.Availability a = availability.get(event.getId());
            return a == null ? new EventSummary(event, 0, null)
                    : new EventSummary(event, a.getAvailable(), a.getMinPrice());
        });
    }

    /** GET /events/{id}: the event with all seats. Also what booking-service's CatalogClient calls. */
    @Transactional(readOnly = true)
    public Event get(Long id, Actor actor) {
        Event event = events.findWithSeats(id).orElseThrow(() -> new EventNotFoundException(id));
        if (event.getStatus() == EventStatus.DRAFT && !canManage(event, actor)) {
            throw new EventNotFoundException(id);
        }
        return event;
    }

    @Transactional
    public Event create(Actor actor, NewEvent command) {
        if (!actor.canCreateEvents()) {
            throw new AccessDeniedException("Only organizers and admins can create events");
        }
        Event event = Event.draft(actor.id(), command.title(), command.description(), command.venue(),
                command.startsAt(), command.currency(), clock.instant());
        event.addSeats(command.seats());
        return events.save(event);
    }

    @Transactional
    public Event changeStatus(Long id, EventStatus target, Actor actor) {
        Event event = events.findWithSeats(id).orElseThrow(() -> new EventNotFoundException(id));
        if (!canManage(event, actor)) {
            if (event.getStatus() == EventStatus.DRAFT) {
                throw new EventNotFoundException(id);
            }
            throw new AccessDeniedException("Only the organizer of event " + id + " or an admin can change it");
        }
        event.changeStatus(target, clock.instant());
        return event;                                    // dirty checking writes it on commit
    }

    private static boolean canManage(Event event, Actor actor) {
        return actor.admin() || (actor.organizer() && event.isOwnedBy(actor.id()));
    }
}
