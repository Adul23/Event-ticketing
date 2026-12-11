package kz.kbtu.ticketing.catalog.persistence;

import kz.kbtu.ticketing.catalog.domain.Event;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface EventRepository extends JpaRepository<Event, Long>, JpaSpecificationExecutor<Event> {

    /** One query for the event and all its seats (GET /events/{id}). Never paged, so the fetch join is safe. */
    @Query("select e from Event e left join fetch e.seats where e.id = :id")
    Optional<Event> findWithSeats(@Param("id") Long id);
}
