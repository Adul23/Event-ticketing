package kz.kbtu.ticketing.catalog.config;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import java.time.Duration;

/** app.outbox.*: how the outbox relay polls and how long published rows are kept. */
@Validated
@ConfigurationProperties(prefix = "app.outbox")
public record OutboxProperties(@Min(1) @Max(1000) int batchSize,
                               @NotNull Duration sendTimeout,
                               @NotNull Duration retention) {
}
