package kz.kbtu.ticketing.notification.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

import java.time.Duration;
import java.time.ZoneId;

@ConfigurationProperties("app.notification")
public record NotificationProperties(@DefaultValue("log") String sender,
                                     @DefaultValue("30s") Duration retryDelay,
                                     @DefaultValue("50") int dispatchBatchSize,
                                     @DefaultValue("Asia/Almaty") ZoneId timeZone,
                                     @DefaultValue("no-reply@ticketing.local") String mailFrom) {
}
