package kz.kbtu.ticketing.booking.config;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/** app.card.hmac-key, bound from env APP_CARD_HMAC_KEY. No default: the app refuses to start without it. */
@Validated
@ConfigurationProperties(prefix = "app.card")
public record CardProperties(@NotBlank @Size(min = 32) String hmacKey) {
}
