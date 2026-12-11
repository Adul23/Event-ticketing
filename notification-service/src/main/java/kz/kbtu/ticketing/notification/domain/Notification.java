package kz.kbtu.ticketing.notification.domain;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

@Entity
@Table(name = "notifications")
public class Notification {

    public static final int MAX_ATTEMPTS = 3;
    public static final Duration REMINDER_BEFORE_START = Duration.ofHours(24);

    @Id
    private UUID id;

    @Column(name = "recipient_id", nullable = false, length = 64)
    private String recipientId;

    @Column(name = "recipient_email", length = 254)
    private String recipientEmail;

    @Column(name = "booking_id", nullable = false)
    private UUID bookingId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private NotificationType type;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private NotificationStatus status;

    @Column(nullable = false, length = 200)
    private String subject;

    @Column(nullable = false, length = 2000)
    private String body;

    @Column(name = "scheduled_at", nullable = false)
    private Instant scheduledAt;

    @Column(name = "sent_at")
    private Instant sentAt;

    @Column(name = "read_at")
    private Instant readAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Version
    private Long version;

    @OneToMany(mappedBy = "notification", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("attemptNo ASC")
    private List<Delivery> deliveries = new ArrayList<>();

    protected Notification() {
    }

    private Notification(NotificationType type, String recipientId, String recipientEmail, UUID bookingId,
                         String subject, String body, Instant scheduledAt, Instant now) {
        this.id = UUID.randomUUID();
        this.type = Objects.requireNonNull(type, "type");
        this.recipientId = requireText(recipientId, "recipientId");
        this.recipientEmail = recipientEmail;
        this.bookingId = Objects.requireNonNull(bookingId, "bookingId");
        this.subject = requireText(subject, "subject");
        this.body = requireText(body, "body");
        this.scheduledAt = Objects.requireNonNull(scheduledAt, "scheduledAt");
        this.createdAt = Objects.requireNonNull(now, "now");
        this.status = NotificationStatus.PENDING;
    }

    public static Notification immediate(NotificationType type, String recipientId, String recipientEmail,
                                         UUID bookingId, String subject, String body, Instant now) {
        if (type == NotificationType.REMINDER) {
            throw new IllegalArgumentException("Use Notification.reminder(...) for reminders");
        }
        return new Notification(type, recipientId, recipientEmail, bookingId, subject, body, now, now);
    }

    public static Optional<Notification> reminder(String recipientId, String recipientEmail, UUID bookingId,
                                                  String subject, String body, Instant eventStartsAt, Instant now) {
        Instant sendAt = Objects.requireNonNull(eventStartsAt, "eventStartsAt").minus(REMINDER_BEFORE_START);
        if (!sendAt.isAfter(now)) {
            return Optional.empty();
        }
        return Optional.of(new Notification(NotificationType.REMINDER, recipientId, recipientEmail, bookingId,
                subject, body, sendAt, now));
    }

    public boolean isDue(Instant now) {
        return status == NotificationStatus.PENDING && !scheduledAt.isAfter(now);
    }

    public int attempts() {
        return deliveries.size();
    }

    public void recordSuccess(String channel, Instant now) {
        requirePending("send");
        deliveries.add(Delivery.success(this, attempts() + 1, channel, now));
        status = NotificationStatus.SENT;
        sentAt = now;
    }

    public void recordFailure(String channel, String error, Duration retryDelay, Instant now) {
        requirePending("send");
        deliveries.add(Delivery.failure(this, attempts() + 1, channel, error, now));
        if (attempts() >= MAX_ATTEMPTS) {
            status = NotificationStatus.FAILED;
        } else {
            scheduledAt = now.plus(retryDelay.multipliedBy(attempts()));
        }
    }

    public void cancelReminder() {
        if (type != NotificationType.REMINDER) {
            throw new NotificationStateException("Only a reminder can be cancelled, this is " + type);
        }
        if (status == NotificationStatus.PENDING) {
            status = NotificationStatus.CANCELLED;
        }
    }

    public void reopenForManualRetry(Instant now) {
        if (status != NotificationStatus.FAILED) {
            throw new NotificationStateException("Only a FAILED notification can be retried, status is " + status);
        }
        status = NotificationStatus.PENDING;
        scheduledAt = now;
    }

    public void markRead(Instant now) {
        if (status != NotificationStatus.SENT) {
            throw new NotificationStateException("Only a SENT notification can be marked as read, status is " + status);
        }
        if (readAt == null) {
            readAt = now;
        }
    }

    public boolean isOwnedBy(String userId) {
        return recipientId.equals(userId);
    }

    private void requirePending(String action) {
        if (status != NotificationStatus.PENDING) {
            throw new NotificationStateException("Cannot " + action + " a notification in status " + status);
        }
    }

    private static String requireText(String value, String name) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(name + " must not be blank");
        }
        return value;
    }

    public UUID getId() {
        return id;
    }

    public String getRecipientId() {
        return recipientId;
    }

    public String getRecipientEmail() {
        return recipientEmail;
    }

    public UUID getBookingId() {
        return bookingId;
    }

    public NotificationType getType() {
        return type;
    }

    public NotificationStatus getStatus() {
        return status;
    }

    public String getSubject() {
        return subject;
    }

    public String getBody() {
        return body;
    }

    public Instant getScheduledAt() {
        return scheduledAt;
    }

    public Instant getSentAt() {
        return sentAt;
    }

    public Instant getReadAt() {
        return readAt;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public List<Delivery> getDeliveries() {
        return Collections.unmodifiableList(deliveries);
    }
}
