package kz.kbtu.ticketing.catalog.persistence;

import jakarta.persistence.LockModeType;
import kz.kbtu.ticketing.catalog.domain.Seat;
import kz.kbtu.ticketing.catalog.domain.SeatStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface SeatRepository extends JpaRepository<Seat, Long> {

    /**
     * SELECT ... FOR UPDATE, always in id order: two bookings asking for overlapping seats
     * lock them in the same order, so they wait for each other instead of deadlocking.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from Seat s where s.id in :ids order by s.id")
    List<Seat> lockAllById(@Param("ids") Collection<Long> ids);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from Seat s where s.bookingId = :bookingId order by s.id")
    List<Seat> lockAllByBookingId(@Param("bookingId") UUID bookingId);

    /** Free seats and the lowest free price per event, for one page of the event list. */
    @Query("""
            select s.event.id as eventId, count(s) as available, min(s.price) as minPrice
            from Seat s
            where s.event.id in :eventIds and s.status = :status
            group by s.event.id
            """)
    List<Availability> availability(@Param("eventIds") Collection<Long> eventIds,
                                    @Param("status") SeatStatus status);

    interface Availability {
        Long getEventId();

        long getAvailable();

        BigDecimal getMinPrice();
    }
}
