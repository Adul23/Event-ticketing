package kz.kbtu.ticketing.gateway;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.reactive.server.WebTestClient;

import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Starts the gateway against four tiny local HTTP servers (one per service) that answer
 * with their own name and echo the Authorization and X-Correlation-Id they received.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "app.cors.allowed-origins=http://localhost:3000, http://demo.test")
class GatewayRoutingTest {

    private static final Map<String, HttpServer> SERVERS = new ConcurrentHashMap<>();

    @Autowired
    WebTestClient client;

    @BeforeAll
    static void startFakeServices() throws IOException {
        for (String name : List.of("identity", "catalog", "booking", "notification")) {
            HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
            server.createContext("/", exchange -> {
                var req = exchange.getRequestHeaders();
                String body = name + "|" + exchange.getRequestURI().getPath()
                        + "|" + req.getFirst("Authorization") + "|" + req.getFirst("X-Correlation-Id");
                // like the real services: echo the correlation id (must not be duplicated)
                exchange.getResponseHeaders().add("X-Correlation-Id", req.getFirst("X-Correlation-Id"));
                byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
                exchange.sendResponseHeaders(200, bytes.length);
                exchange.getResponseBody().write(bytes);
                exchange.close();
            });
            server.start();
            SERVERS.put(name, server);
        }
    }

    @AfterAll
    static void stopFakeServices() {
        SERVERS.values().forEach(s -> s.stop(0));
    }

    @DynamicPropertySource
    static void serviceUris(DynamicPropertyRegistry registry) {
        for (String name : List.of("identity", "catalog", "booking", "notification")) {
            registry.add("app.services." + name,
                    () -> "http://127.0.0.1:" + SERVERS.get(name).getAddress().getPort());
        }
    }

    @Test
    void routesEachPrefixToItsService() {
        expectRoutedTo("/api/v1/auth/login", "identity");
        expectRoutedTo("/api/v1/users/me", "identity");
        expectRoutedTo("/api/v1/events/1", "catalog");
        expectRoutedTo("/api/v1/bookings", "booking");
        expectRoutedTo("/api/v1/notifications/stats", "notification");
    }

    @Test
    void forwardsAuthorizationAndCorrelationId() {
        client.get().uri("/api/v1/bookings/42")
                .header(HttpHeaders.AUTHORIZATION, "Bearer abc.def.ghi")
                .header("X-Correlation-Id", "demo-1")
                .exchange()
                .expectStatus().isOk()
                .expectHeader().valueEquals("X-Correlation-Id", "demo-1")   // exactly one value
                .expectBody(String.class).isEqualTo("booking|/api/v1/bookings/42|Bearer abc.def.ghi|demo-1");
    }

    @Test
    void doesNotRouteActuatorOrUnknownPaths() {
        client.get().uri("/actuator/env").exchange().expectStatus().isNotFound();
        client.get().uri("/api/v1/unknown").exchange().expectStatus().isNotFound();
    }

    @Test
    void answersCorsPreflightForAllowedOrigin() {
        client.options().uri("/api/v1/bookings")
                .header(HttpHeaders.ORIGIN, "http://demo.test")
                .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "POST")
                .header(HttpHeaders.ACCESS_CONTROL_REQUEST_HEADERS, "authorization,content-type")
                .exchange()
                .expectStatus().isOk()
                .expectHeader().valueEquals(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, "http://demo.test");
    }

    @Test
    void rejectsCorsPreflightForOtherOrigin() {
        client.options().uri("/api/v1/bookings")
                .header(HttpHeaders.ORIGIN, "http://evil.test")
                .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "POST")
                .exchange()
                .expectStatus().isForbidden();
    }

    private void expectRoutedTo(String path, String service) {
        client.get().uri(path).exchange()
                .expectStatus().isOk()
                .expectBody(String.class).value(body -> org.assertj.core.api.Assertions
                        .assertThat(body).startsWith(service + "|" + path + "|"));
    }
}
