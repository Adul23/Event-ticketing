package kz.kbtu.ticketing.notification.sender;

import kz.kbtu.ticketing.notification.domain.Notification;

public interface NotificationSender {

    String channel();

    void send(Notification notification);
}
