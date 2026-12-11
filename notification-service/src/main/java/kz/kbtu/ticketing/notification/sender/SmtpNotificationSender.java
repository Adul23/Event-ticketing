package kz.kbtu.ticketing.notification.sender;

import kz.kbtu.ticketing.notification.config.NotificationProperties;
import kz.kbtu.ticketing.notification.domain.Notification;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name = "app.notification.sender", havingValue = "smtp")
public class SmtpNotificationSender implements NotificationSender {

    private final JavaMailSender mailSender;
    private final String from;

    public SmtpNotificationSender(JavaMailSender mailSender, NotificationProperties properties) {
        this.mailSender = mailSender;
        this.from = properties.mailFrom();
    }

    @Override
    public String channel() {
        return "EMAIL";
    }

    @Override
    public void send(Notification n) {
        if (n.getRecipientEmail() == null) {
            throw new NotificationSendException("No e-mail address for recipient " + n.getRecipientId());
        }
        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(from);
        message.setTo(n.getRecipientEmail());
        message.setSubject(n.getSubject());
        message.setText(n.getBody());
        try {
            mailSender.send(message);
        } catch (MailException e) {
            throw new NotificationSendException("SMTP error: " + e.getMessage(), e);
        }
    }
}
