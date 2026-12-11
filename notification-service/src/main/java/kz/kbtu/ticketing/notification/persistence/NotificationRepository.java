package kz.kbtu.ticketing.notification.persistence;

import jakarta.persistence.LockModeType;
import jakarta.persistence.QueryHint;
import kz.kbtu.ticketing.notification.domain.Notification;
import kz.kbtu.ticketing.notification.domain.NotificationStatus;
import kz.kbtu.ticketing.notification.domain.NotificationType;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.QueryHints;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface NotificationRepository extends JpaRepository<Notification, UUID>,
        JpaSpecificationExecutor<Notification> {

    @EntityGraph(attributePaths = "deliveries")
    Optional<Notification> findWithDeliveriesById(UUID id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @QueryHints(@QueryHint(name = "jakarta.persistence.lock.timeout", value = "-2"))
    @Query("""
            select n from Notification n
            where n.status = kz.kbtu.ticketing.notification.domain.NotificationStatus.PENDING
              and n.scheduledAt <= :now
            order by n.scheduledAt
            """)
    List<Notification> findDue(Instant now, Limit limit);

    Optional<Notification> findByBookingIdAndType(UUID bookingId, NotificationType type);

    boolean existsByBookingIdAndType(UUID bookingId, NotificationType type);

    @Query("select n.status as status, n.type as type, count(n) as total from Notification n group by n.status, n.type")
    List<StatsRow> countByStatusAndType();

    interface StatsRow {
        NotificationStatus getStatus();

        NotificationType getType();

        long getTotal();
    }
}
