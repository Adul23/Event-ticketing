package kz.kbtu.ticketing.booking.catalog;

import io.github.resilience4j.circuitbreaker.CallNotPermittedException;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import kz.kbtu.ticketing.booking.application.CatalogEvent;
import kz.kbtu.ticketing.booking.application.EventNotFoundException;
import kz.kbtu.ticketing.booking.config.CatalogProperties;
import kz.kbtu.ticketing.booking.domain.Money;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

/**
 * Week 10: MockRestServiceServer instead of a real Catalog. Tests the error mapping and the
 * fallback methods directly (the @Retry / @CircuitBreaker aspects need a Spring context).
 */
class CatalogGatewayTest {

    private static final String EVENT_JSON = """
            {"id": 1, "title": "Gala", "startsAt": "2027-03-15T14:00:00Z", "status": "ON_SALE", "onSale": true,
             "currency": "KZT", "organizerId": "org-1",
             "seats": [{"id": 10, "label": "A-1", "price": {"amount": 15000.00, "currency": "KZT"}, "status": "AVAILABLE"}]}
            """;

    private final CatalogProperties properties = new CatalogProperties(
            "http://catalog", Duration.ofSeconds(1), Duration.ofSeconds(2), Duration.ofMinutes(10));

    private MockRestServiceServer server;
    private CatalogSnapshotCache cache;
    private CatalogGateway gateway;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = CatalogClientConfig.configure(RestClient.builder(), properties);
        server = MockRestServiceServer.bindTo(builder).build();
        cache = new CatalogSnapshotCache(properties);
        gateway = new CatalogGateway(CatalogClientConfig.createClient(builder.build()), cache);
    }

    @Test
    void readsTheCatalogContractAndCachesTheSnapshot() {
        server.expect(requestTo("http://catalog/api/v1/events/1"))
                .andRespond(withSuccess(EVENT_JSON, MediaType.APPLICATION_JSON));

        CatalogEvent event = gateway.findEvent(1L);

        assertThat(event.onSale()).isTrue();
        assertThat(event.startsAt()).isEqualTo(Instant.parse("2027-03-15T14:00:00Z"));
        assertThat(event.seats()).containsExactly(new CatalogEvent.Seat(10L, "A-1", Money.of("15000", "KZT")));
        assertThat(cache.get(1L)).contains(event);
    }

    @Test
    void notFoundBecomesOurNotFound() {
        server.expect(requestTo("http://catalog/api/v1/events/9")).andRespond(withStatus(HttpStatus.NOT_FOUND));

        assertThatThrownBy(() -> gateway.findEvent(9L)).isInstanceOf(EventNotFoundException.class);  // -> 404
    }

    @Test
    void otherClientErrorBecomes422() {
        server.expect(requestTo("http://catalog/api/v1/events/1")).andRespond(withStatus(HttpStatus.BAD_REQUEST));

        assertThatThrownBy(() -> gateway.findEvent(1L)).isInstanceOf(CatalogRejectedException.class); // -> 422
    }

    @Test
    void serverErrorBecomesUnavailable() {
        server.expect(requestTo("http://catalog/api/v1/events/1")).andRespond(withServerError());

        assertThatThrownBy(() -> gateway.findEvent(1L)).isInstanceOf(CatalogUnavailableException.class); // -> 503
    }

    @Test
    void fallbackUsesTheCachedSnapshot() {
        var snapshot = new CatalogEvent(1L, Instant.now(), true, List.of());
        cache.put(snapshot);

        assertThat(gateway.cachedSnapshot(1L, new CatalogUnavailableException("down", null))).isEqualTo(snapshot);
        assertThat(gateway.cachedSnapshot(1L,
                CallNotPermittedException.createCallNotPermittedException(CircuitBreaker.ofDefaults("catalog"))))
                .isEqualTo(snapshot);
    }

    @Test
    void fallbackWithoutSnapshotIs503() {
        var down = new CatalogUnavailableException("down", null);

        assertThatThrownBy(() -> gateway.cachedSnapshot(2L, down)).isSameAs(down);
        assertThatThrownBy(() -> gateway.cachedSnapshot(2L,
                CallNotPermittedException.createCallNotPermittedException(CircuitBreaker.ofDefaults("catalog"))))
                .isInstanceOf(CatalogUnavailableException.class);
    }
}
