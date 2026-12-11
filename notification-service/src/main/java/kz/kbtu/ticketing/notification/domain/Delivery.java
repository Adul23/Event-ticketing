package kz.kbtu.ticketing.notification.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.time.Instant;

@Entity
@Table(name = "deliveries")
public class Delivery {

    static final int MAX_ERROR_LENGTH = 500;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "notification_id", nullable = false)
    private Notification notification;

    @Column(name = "attempt_no", nullable = false)
    private int attemptNo;

    @Column(nullable = false, length = 20)
    private String channel;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private DeliveryOutcome outcome;

    @Column(length = MAX_ERROR_LENGTH)
    private String error;

    @Column(name = "attempted_at", nullable = false)
    private Instant attemptedAt;

    protected Delivery() {
    }

    private Delivery(Notification notification, int attemptNo, String channel,
                     DeliveryOutcome outcome, String error, Instant attemptedAt) {
        this.notification = notification;
        this.attemptNo = attemptNo;
        this.channel = channel;
        this.outcome = outcome;
        this.error = error;
        this.attemptedAt = attemptedAt;
    }

    static Delivery success(Notification notification, int attemptNo, String channel, Instant at) {
        return new Delivery(notification, attemptNo, channel, DeliveryOutcome.SUCCESS, null, at);
    }

    static Delivery failure(Notification notification, int attemptNo, String channel, String error, Instant at) {
        String text = error == null || error.isBlank() ? "unknown error" : error;
        if (text.length() > MAX_ERROR_LENGTH) {
            text = text.substring(0, MAX_ERROR_LENGTH);
        }
        return new Delivery(notification, attemptNo, channel, DeliveryOutcome.FAILURE, text, at);
    }

    public Long getId() {
        return id;
    }

    public int getAttemptNo() {
        return attemptNo;
    }

    public String getChannel() {
        return channel;
    }

    public DeliveryOutcome getOutcome() {
        return outcome;
    }

    public String getError() {
        return error;
    }

    public Instant getAttemptedAt() {
        return attemptedAt;
    }
}
