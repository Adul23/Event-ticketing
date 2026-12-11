package kz.kbtu.ticketing.notification.sender;

import kz.kbtu.ticketing.notification.domain.Notification;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name = "app.notification.sender", havingValue = "log", matchIfMissing = true)
public class LogNotificationSender implements NotificationSender {

    static final String FAILING_DOMAIN = "@fail.test";

    private static final Logger log = LoggerFactory.getLogger(LogNotificationSender.class);

    @Override
    public String channel() {
        return "LOG";
    }

    @Override
    public void send(Notification n) {
        String email = n.getRecipientEmail();
        if (email != null && email.endsWith(FAILING_DOMAIN)) {
            throw new NotificationSendException("Test recipient " + FAILING_DOMAIN + " always fails");
        }
        log.info("NOTIFICATION {} to {} <{}>: {} | {}", n.getType(), n.getRecipientId(),
                email == null ? "no email" : email, n.getSubject(), n.getBody().replace('\n', ' '));
    }
}
