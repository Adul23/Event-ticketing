package kz.kbtu.ticketing.booking.catalog;

import com.github.tomakehurst.wiremock.WireMockServer;
import kz.kbtu.ticketing.booking.config.CatalogProperties;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.web.client.RestClient;

import java.time.Duration;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.get;
import static com.github.tomakehurst.wiremock.core.WireMockConfiguration.wireMockConfig;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Week 10: a real HTTP server that answers too slowly. The read timeout must turn it into a 503. */
class CatalogTimeoutTest {

    private WireMockServer catalog;

    @BeforeEach
    void start() {
        catalog = new WireMockServer(wireMockConfig().dynamicPort());
        catalog.start();
    }

    @AfterEach
    void stop() {
        catalog.stop();
    }

    @Test
    void slowCatalogIsUnavailable() {
        catalog.stubFor(get("/api/v1/events/1").willReturn(aResponse()
                .withHeader("Content-Type", "application/json").withBody("{}")
                .withFixedDelay(1_500)));                                   // longer than the read timeout
        var properties = new CatalogProperties(catalog.baseUrl(),
                Duration.ofSeconds(1), Duration.ofMillis(300), Duration.ofMinutes(10));
        var client = CatalogClientConfig.createClient(
                CatalogClientConfig.configure(RestClient.builder(), properties).build());
        var gateway = new CatalogGateway(client, new CatalogSnapshotCache(properties));

        assertThatThrownBy(() -> gateway.findEvent(1L)).isInstanceOf(CatalogUnavailableException.class);
    }
}
