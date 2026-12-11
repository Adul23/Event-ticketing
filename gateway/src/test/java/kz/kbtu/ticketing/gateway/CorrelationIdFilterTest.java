package kz.kbtu.ticketing.gateway;

import org.junit.jupiter.api.Test;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;

class CorrelationIdFilterTest {

    private final CorrelationIdFilter filter = new CorrelationIdFilter();

    @Test
    void keepsValidIdFromClientAndReturnsIt() {
        var exchange = MockServerWebExchange.from(
                MockServerHttpRequest.get("/api/v1/events").header(CorrelationIdFilter.HEADER, "abc-123"));

        String forwarded = run(exchange);

        assertThat(forwarded).isEqualTo("abc-123");
        assertThat(exchange.getResponse().getHeaders().getFirst(CorrelationIdFilter.HEADER)).isEqualTo("abc-123");
    }

    @Test
    void generatesIdWhenMissing() {
        var exchange = MockServerWebExchange.from(MockServerHttpRequest.get("/api/v1/events"));

        String forwarded = run(exchange);

        assertThat(forwarded).hasSize(36);
        assertThat(exchange.getResponse().getHeaders().getFirst(CorrelationIdFilter.HEADER)).isEqualTo(forwarded);
    }

    @Test
    void replacesTooLongId() {
        String tooLong = "x".repeat(CorrelationIdFilter.MAX_LENGTH + 1);
        var exchange = MockServerWebExchange.from(
                MockServerHttpRequest.get("/api/v1/events").header(CorrelationIdFilter.HEADER, tooLong));

        assertThat(run(exchange)).isNotEqualTo(tooLong).hasSize(36);
    }

    @Test
    void doesNotTouchAuthorizationHeader() {
        var exchange = MockServerWebExchange.from(
                MockServerHttpRequest.get("/api/v1/bookings").header("Authorization", "Bearer t0ken"));
        AtomicReference<ServerWebExchange> seen = new AtomicReference<>();

        filter.filter(exchange, captureInto(seen)).block();

        assertThat(seen.get().getRequest().getHeaders().getFirst("Authorization")).isEqualTo("Bearer t0ken");
    }

    private String run(ServerWebExchange exchange) {
        AtomicReference<ServerWebExchange> seen = new AtomicReference<>();
        filter.filter(exchange, captureInto(seen)).block();
        return seen.get().getRequest().getHeaders().getFirst(CorrelationIdFilter.HEADER);
    }

    private static GatewayFilterChain captureInto(AtomicReference<ServerWebExchange> seen) {
        return ex -> {
            seen.set(ex);
            return Mono.empty();
        };
    }
}
