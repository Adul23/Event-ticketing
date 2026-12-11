package kz.kbtu.ticketing.booking.persistence;

import kz.kbtu.ticketing.booking.domain.BookingStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

interface BookingJpaRepository extends JpaRepository<BookingEntity, UUID> {

    /** Only the owner's id, for the ownership check (no items, no entity). */
    @Query("select b.buyerId from BookingEntity b where b.id = :id")
    Optional<String> findBuyerIdById(@Param("id") UUID id);

    /** One booking with its items in one SELECT (LEFT JOIN), not 1 + N. */
    @EntityGraph(attributePaths = "items")
    Optional<BookingEntity> findWithItemsById(UUID id);

    /**
     * Search, query 1 of 2: only the ids of one page. Every filter is optional (null = no filter).
     * We do not fetch items here: LIMIT/OFFSET together with a collection fetch join would make
     * Hibernate load ALL rows and page in memory.
     */
    @Query(value = """
            select b.id from BookingEntity b
            where (:buyerId is null or b.buyerId = :buyerId)
              and (:status  is null or b.status  = :status)
              and (:eventId is null or b.eventId = :eventId)
            """,
            countQuery = """
            select count(b) from BookingEntity b
            where (:buyerId is null or b.buyerId = :buyerId)
              and (:status  is null or b.status  = :status)
              and (:eventId is null or b.eventId = :eventId)
            """)
    Page<UUID> searchIds(@Param("buyerId") String buyerId,
                         @Param("status") BookingStatus status,
                         @Param("eventId") Long eventId,
                         Pageable pageable);

    /** Search, query 2 of 2: those bookings with their items in one SELECT (entity graph). */
    @EntityGraph(attributePaths = "items")
    List<BookingEntity> findAllByIdIn(Collection<UUID> ids);
}
