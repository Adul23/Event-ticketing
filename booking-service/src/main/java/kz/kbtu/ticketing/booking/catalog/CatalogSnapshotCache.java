package kz.kbtu.ticketing.booking.catalog;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import kz.kbtu.ticketing.booking.application.CatalogEvent;
import kz.kbtu.ticketing.booking.config.CatalogProperties;
import org.springframework.stereotype.Component;

import java.util.Optional;

/**
 * Last good answer from Catalog per event, kept at most app.catalog.snapshot-ttl (10 min).
 * Used only as the fallback when Catalog is down (week 10, "value from the cache").
 * Caches the DTO record, never an entity (week 9).
 */
@Component
public class CatalogSnapshotCache {

    private final Cache<Long, CatalogEvent> snapshots;

    public CatalogSnapshotCache(CatalogProperties properties) {
        this.snapshots = Caffeine.newBuilder()
                .maximumSize(1_000)
                .expireAfterWrite(properties.snapshotTtl())
                .build();
    }

    public void put(CatalogEvent event) {
        snapshots.put(event.id(), event);
    }

    public Optional<CatalogEvent> get(Long eventId) {
        return Optional.ofNullable(snapshots.getIfPresent(eventId));
    }
}
