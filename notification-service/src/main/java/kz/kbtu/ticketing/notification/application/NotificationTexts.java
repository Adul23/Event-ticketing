package kz.kbtu.ticketing.notification.application;

import kz.kbtu.ticketing.common.events.BookingCancelled;
import kz.kbtu.ticketing.common.events.BookingConfirmed;
import kz.kbtu.ticketing.notification.config.NotificationProperties;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

@Component
public class NotificationTexts {

    private final DateTimeFormatter dateTime;

    public NotificationTexts(NotificationProperties properties) {
        this.dateTime = DateTimeFormatter.ofPattern("d MMM yyyy, HH:mm", Locale.ENGLISH)
                .withZone(properties.timeZone());
    }

    public String confirmedSubject(BookingConfirmed e) {
        return "Your tickets are confirmed: " + title(e.eventTitle());
    }

    public String confirmedBody(BookingConfirmed e) {
        return "Booking " + e.bookingId() + " is confirmed.\n"
                + "Event: " + title(e.eventTitle()) + ", starts " + when(e.startsAt()) + ".\n"
                + "Seats: " + seats(e.seatIds()) + ". Total: " + money(e.amount(), e.currency()) + ".";
    }

    public String reminderSubject(BookingConfirmed e) {
        return "Starts in 24 hours: " + title(e.eventTitle());
    }

    public String reminderBody(BookingConfirmed e) {
        return "Reminder: " + title(e.eventTitle()) + " starts " + when(e.startsAt()) + ".\n"
                + "Your seats: " + seats(e.seatIds()) + ". Booking " + e.bookingId() + ".";
    }

    public String cancelledSubject(BookingCancelled e) {
        return "Your booking was cancelled: " + title(e.eventTitle());
    }

    public String cancelledBody(BookingCancelled e) {
        String reason = e.reason() == null ? null : e.reason().name();
        return "Booking " + e.bookingId() + " was cancelled: " + reason(reason) + ".\n"
                + "Event: " + title(e.eventTitle()) + ". Seats: " + seats(e.seatIds()) + ".";
    }

    static String reason(String reason) {
        if (reason == null) {
            return "no reason given";
        }
        return switch (reason) {
            case "PAYMENT_DECLINED" -> "the payment was declined, the seats were released";
            case "CUSTOMER_CANCELLED" -> "you cancelled it, the seats were released";
            case "SEATS_REJECTED" -> "the seats were already taken";
            default -> reason.toLowerCase(Locale.ROOT).replace('_', ' ');
        };
    }

    private String when(Instant startsAt) {
        return startsAt == null ? "(time to be announced)" : dateTime.format(startsAt);
    }

    private static String title(String eventTitle) {
        return eventTitle == null || eventTitle.isBlank() ? "your event" : eventTitle;
    }

    private static String seats(List<Long> seatIds) {
        if (seatIds == null || seatIds.isEmpty()) {
            return "-";
        }
        return seatIds.stream().map(String::valueOf).collect(Collectors.joining(", "));
    }

    private static String money(BigDecimal amount, String currency) {
        if (amount == null) {
            return "-";
        }
        return amount.toPlainString() + (currency == null ? "" : " " + currency);
    }
}
