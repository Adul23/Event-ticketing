package kz.kbtu.ticketing.catalog.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Objects;
import java.util.UUID;

/**
 * One seat of one event. bookingId is set exactly when the seat is HELD or SOLD
 * (a CHECK constraint in V1 enforces the same rule in the database).
 */
@Entity
@Table(name = "seats")
public class Seat {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "event_id", nullable = false)
    private Event event;

    @Column(nullable = false, length = 32)
    private String label;

    @Column(name = "price_amount", nullable = false, precision = 12, scale = 2)
    private BigDecimal price;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private SeatStatus status;

    @Column(name = "booking_id")
    private UUID bookingId;

    @Version
    private long version;

    protected Seat() {
    }

    Seat(Event event, String label, BigDecimal price) {
        this.event = Objects.requireNonNull(event, "event");
        this.label = Objects.requireNonNull(label, "label");
        Objects.requireNonNull(price, "price");
        if (price.signum() < 0) {
            throw new EventRuleException("Seat price cannot be negative: " + price);
        }
        if (price.stripTrailingZeros().scale() > 2) {
            throw new EventRuleException("Seat price has more than 2 decimals: " + price);
        }
        this.price = price.setScale(2, RoundingMode.UNNECESSARY);
        this.status = SeatStatus.AVAILABLE;
    }

    /** Free, or already held for this same booking (a redelivered request must not fail). */
    public boolean isAvailableFor(UUID booking) {
        return status == SeatStatus.AVAILABLE || (status == SeatStatus.HELD && booking.equals(bookingId));
    }

    public void hold(UUID booking) {
        if (!isAvailableFor(booking)) {
            throw new SeatStateException("Seat " + id + " is " + status + ", cannot hold it for booking " + booking);
        }
        status = SeatStatus.HELD;
        bookingId = booking;
    }

    public void sell(UUID booking) {
        if (status != SeatStatus.HELD || !booking.equals(bookingId)) {
            throw new SeatStateException("Seat " + id + " is not HELD for booking " + booking);
        }
        status = SeatStatus.SOLD;
    }

    /** HELD or SOLD -> AVAILABLE, only by the booking that has the seat. */
    public void release(UUID booking) {
        if (status == SeatStatus.AVAILABLE || !booking.equals(bookingId)) {
            throw new SeatStateException("Seat " + id + " does not belong to booking " + booking);
        }
        status = SeatStatus.AVAILABLE;
        bookingId = null;
    }

    public boolean belongsTo(Long eventId) {
        return event.getId().equals(eventId);
    }

    public Long getId() {
        return id;
    }

    public Event getEvent() {
        return event;
    }

    public String getLabel() {
        return label;
    }

    public BigDecimal getPrice() {
        return price;
    }

    public SeatStatus getStatus() {
        return status;
    }

    public UUID getBookingId() {
        return bookingId;
    }
}
