package kz.kbtu.ticketing.booking.config;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import java.time.Duration;

/** app.catalog.*: where catalog-service is and how long we wait for it (week 10: connect 1 s, read 2 s). */
@Validated
@ConfigurationProperties(prefix = "app.catalog")
public record CatalogProperties(@NotBlank String baseUrl,
                                @NotNull Duration connectTimeout,
                                @NotNull Duration readTimeout,
                                @NotNull Duration snapshotTtl) {
}
