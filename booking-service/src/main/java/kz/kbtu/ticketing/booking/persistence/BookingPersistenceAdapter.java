package kz.kbtu.ticketing.booking.persistence;

import kz.kbtu.ticketing.booking.domain.Booking;
import kz.kbtu.ticketing.booking.domain.BookingStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * What the application layer uses to load and save bookings. Takes and returns domain objects only.
 * Transactions are started by the application layer, not here.
 */
@Component
public class BookingPersistenceAdapter {

    private final BookingJpaRepository repository;
    private final BookingPersistenceMapper mapper;

    public BookingPersistenceAdapter(BookingJpaRepository repository, BookingPersistenceMapper mapper) {
        this.repository = repository;
        this.mapper = mapper;
    }

    public Optional<Booking> findById(UUID id) {
        return repository.findWithItemsById(id).map(mapper::toDomain);
    }

    /** Who owns the booking, or empty if there is no such booking. */
    public Optional<String> findBuyerId(UUID id) {
        return repository.findBuyerIdById(id);
    }

    /** Insert a new booking (version == null) or save the new state of an existing one. */
    public Booking save(Booking booking) {
        if (booking.getVersion() == null) {
            return mapper.toDomain(repository.save(mapper.toNewEntity(booking)));
        }
        BookingEntity entity = repository.findWithItemsById(booking.getId())
                .orElseThrow(() -> new ObjectOptimisticLockingFailureException(BookingEntity.class, booking.getId()));
        // Someone changed the booking after we loaded it -> do not overwrite their change.
        if (!entity.getVersion().equals(booking.getVersion())) {
            throw new ObjectOptimisticLockingFailureException(BookingEntity.class, booking.getId());
        }
        entity.updateState(booking.getStatus(), booking.getPaymentStatus(), booking.getStatusReason());
        return mapper.toDomain(entity);
    }

    /** Paged + filtered search in exactly 3 SQL statements (ids, count, bookings with items). */
    public Page<Booking> search(String buyerId, BookingStatus status, Long eventId, Pageable pageable) {
        Page<UUID> ids = repository.searchIds(buyerId, status, eventId, pageable);
        if (ids.isEmpty()) {
            return new PageImpl<>(List.of(), pageable, ids.getTotalElements());
        }
        Map<UUID, BookingEntity> byId = repository.findAllByIdIn(ids.getContent()).stream()
                .collect(Collectors.toMap(BookingEntity::getId, Function.identity()));
        // findAllByIdIn does not keep the page order, so we put them back in the order of the ids.
        return ids.map(id -> mapper.toDomain(byId.get(id)));
    }
}
