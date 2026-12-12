package kz.kbtu.ticketing.booking.catalog;

import io.github.resilience4j.circuitbreaker.CallNotPermittedException;
import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import io.github.resilience4j.retry.annotation.Retry;
import kz.kbtu.ticketing.booking.application.CatalogEvent;
import kz.kbtu.ticketing.booking.application.CatalogPort;
import kz.kbtu.ticketing.booking.application.EventNotFoundException;
import kz.kbtu.ticketing.booking.domain.Money;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.HttpServerErrorException;
import org.springframework.web.client.ResourceAccessException;

import java.math.BigDecimal;
import java.util.Currency;
import java.util.List;

/**
 * The only synchronous call booking makes. Order of the aspects (resilience4j default):
 * Retry( CircuitBreaker( call ) ), so every attempt is counted by the breaker.
 * Only CatalogUnavailableException is retried / counted as a failure (application.yml);
 * 404 and other 4xx are answers, not outages.
 */
@Component
public class CatalogGateway implements CatalogPort {

    private static final Logger log = LoggerFactory.getLogger(CatalogGateway.class);

    private final CatalogClient client;
    private final CatalogSnapshotCache snapshots;

    public CatalogGateway(CatalogClient client, CatalogSnapshotCache snapshots) {
        this.client = client;
        this.snapshots = snapshots;
    }

    @Override
    @Retry(name = "catalog")
    @CircuitBreaker(name = "catalog", fallbackMethod = "cachedSnapshot")
    public CatalogEvent findEvent(Long eventId) {
        CatalogEvent event = toCatalogEvent(call(eventId));
        snapshots.put(event);
        return event;
    }

    /** Fallback 1: Catalog failed (5xx / timeout). */
    CatalogEvent cachedSnapshot(Long eventId, CatalogUnavailableException e) {
        log.warn("Catalog unavailable for event {}, trying the cached snapshot: {}", eventId, e.getMessage());
        return snapshots.get(eventId).orElseThrow(() -> e);
    }

    /** Fallback 2: the breaker is OPEN, Catalog was not even called. */
    CatalogEvent cachedSnapshot(Long eventId, CallNotPermittedException e) {
        return snapshots.get(eventId).orElseThrow(
                () -> new CatalogUnavailableException("Catalog circuit breaker is open", e));
    }

    /** Remote errors -> our own exceptions. Catalog's own error body is never passed on. */
    private CatalogEventResponse call(Long eventId) {
        try {
            return client.getEvent(eventId);
        } catch (HttpClientErrorException.NotFound e) {
            throw new EventNotFoundException(eventId);                                    // -> 404
        } catch (HttpClientErrorException e) {
            throw new CatalogRejectedException("Catalog refused event " + eventId + ": " + e.getStatusCode()); // -> 422
        } catch (HttpServerErrorException | ResourceAccessException e) {
            throw new CatalogUnavailableException("Catalog is unavailable: " + e.getMessage(), e);     // -> 503
        }
    }

    static CatalogEvent toCatalogEvent(CatalogEventResponse response) {
        List<CatalogEvent.Seat> seats = response.seats() == null ? List.of() : response.seats().stream()
                .map(s -> new CatalogEvent.Seat(s.id(), s.label(), toMoney(s.price(), response.currency())))
                .toList();
        return new CatalogEvent(response.id(), response.startsAt(), response.onSale(), seats);
    }

    private static Money toMoney(CatalogEventResponse.Price price, String eventCurrency) {
        BigDecimal amount = price == null ? null : price.amount();
        String currency = price != null && price.currency() != null ? price.currency() : eventCurrency;
        return new Money(amount, Currency.getInstance(currency));
    }
}
