package kz.kbtu.ticketing.booking.application;

/**
 * What the application needs from catalog-service. Implemented in the catalog package
 * (HTTP client + circuit breaker, next steps). An interface here keeps BookingService
 * testable with a mock and independent of HTTP.
 */
public interface CatalogPort {

    /** @throws EventNotFoundException if Catalog does not know the event (-> 404) */
    CatalogEvent findEvent(Long eventId);
}
