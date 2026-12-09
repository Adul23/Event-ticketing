package kz.kbtu.ticketing.booking.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.math.BigDecimal;

/** Table "booking_items" (V1): the "many" side of bookings -> booking_items. */
@Entity
@Table(name = "booking_items")
public class BookingItemEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)   // GENERATED ALWAYS AS IDENTITY in V1
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)  // LAZY: never load the parent by accident
    @JoinColumn(name = "booking_id", nullable = false)
    private BookingEntity booking;

    @Column(name = "seat_id", nullable = false)
    private Long seatId;

    @Column(name = "seat_label", nullable = false, length = 32)
    private String seatLabel;

    @Column(name = "price_amount", nullable = false, precision = 12, scale = 2)
    private BigDecimal priceAmount;

    protected BookingItemEntity() {
        // for JPA
    }

    BookingItemEntity(Long seatId, String seatLabel, BigDecimal priceAmount) {
        this.seatId = seatId;
        this.seatLabel = seatLabel;
        this.priceAmount = priceAmount;
    }

    void setBooking(BookingEntity booking) { this.booking = booking; }
    Long getSeatId() { return seatId; }
    String getSeatLabel() { return seatLabel; }
    BigDecimal getPriceAmount() { return priceAmount; }
}
