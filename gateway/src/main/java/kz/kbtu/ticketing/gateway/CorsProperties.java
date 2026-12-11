package kz.kbtu.ticketing.gateway;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.List;

/** app.cors.allowed-origins: comma-separated, from APP_CORS_ALLOWED_ORIGINS. Empty = no browser origin allowed. */
@ConfigurationProperties("app.cors")
public record CorsProperties(List<String> allowedOrigins) {

    public CorsProperties {
        allowedOrigins = allowedOrigins == null
                ? List.of()
                : allowedOrigins.stream().map(String::trim).filter(o -> !o.isEmpty()).toList();
    }
}
