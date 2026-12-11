package kz.kbtu.ticketing.catalog.domain;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * A concert / match with its seats. Seats are created with the event and never deleted:
 * bookings refer to their ids. Seat state is changed by the saga, not through this class.
 */
@Entity
@Table(name = "events")
public class Event {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "organizer_id", nullable = false, length = 64)
    private String organizerId;

    @Column(nullable = false, length = 200)
    private String title;

    @Column(length = 2000)
    private String description;

    @Column(nullable = false, length = 200)
    private String venue;

    @Column(name = "starts_at", nullable = false)
    private Instant startsAt;

    @JdbcTypeCode(SqlTypes.CHAR)           // CHAR(3) in V1, not VARCHAR: tell Hibernate so validate passes
    @Column(nullable = false, length = 3)
    private String currency;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private EventStatus status;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Version
    private long version;

    @OneToMany(mappedBy = "event", cascade = CascadeType.PERSIST)
    @OrderBy("id")
    private List<Seat> seats = new ArrayList<>();

    protected Event() {
    }

    public static Event draft(String organizerId, String title, String description, String venue,
                              Instant startsAt, String currency, Instant now) {
        Event event = new Event();
        event.organizerId = Objects.requireNonNull(organizerId, "organizerId");
        event.title = Objects.requireNonNull(title, "title");
        event.description = description;
        event.venue = Objects.requireNonNull(venue, "venue");
        event.startsAt = Objects.requireNonNull(startsAt, "startsAt");
        event.currency = Objects.requireNonNull(currency, "currency");
        event.status = EventStatus.DRAFT;
        event.createdAt = now;
        event.updatedAt = now;
        if (!startsAt.isAfter(now)) {
            throw new EventRuleException("An event must start in the future");
        }
        return event;
    }

    /** Seat labels are unique within one event ("A-12" can only exist once). */
    public void addSeats(List<NewSeat> newSeats) {
        Set<String> labels = new HashSet<>();
        seats.forEach(seat -> labels.add(seat.getLabel()));
        for (NewSeat newSeat : newSeats) {
            if (!labels.add(newSeat.label())) {
                throw new EventRuleException("Duplicate seat label " + newSeat.label());
            }
            seats.add(new Seat(this, newSeat.label(), newSeat.price()));
        }
    }

    public void changeStatus(EventStatus target, Instant now) {
        if (target == status) {
            return;
        }
        if (!status.canChangeTo(target)) {
            throw new EventRuleException("Event " + id + " cannot go from " + status + " to " + target);
        }
        if (target == EventStatus.ON_SALE) {
            if (seats.isEmpty()) {
                throw new EventRuleException("Event " + id + " has no seats to sell");
            }
            if (!startsAt.isAfter(now)) {
                throw new EventRuleException("Event " + id + " has already started");
            }
        }
        status = target;
        updatedAt = now;
    }

    /** What Booking checks before taking any money. */
    public boolean isOnSale(Instant now) {
        return status == EventStatus.ON_SALE && startsAt.isAfter(now);
    }

    public boolean isOwnedBy(String userId) {
        return organizerId.equals(userId);
    }

    public record NewSeat(String label, BigDecimal price) {
    }

    public Long getId() {
        return id;
    }

    public String getOrganizerId() {
        return organizerId;
    }

    public String getTitle() {
        return title;
    }

    public String getDescription() {
        return description;
    }

    public String getVenue() {
        return venue;
    }

    public Instant getStartsAt() {
        return startsAt;
    }

    public String getCurrency() {
        return currency;
    }

    public EventStatus getStatus() {
        return status;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public List<Seat> getSeats() {
        return Collections.unmodifiableList(seats);
    }
}
