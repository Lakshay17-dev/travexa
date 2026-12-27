package com.travexa.notification.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "notifications")
public class Notification {

    public enum Status {
        PENDING, SENT, FAILED, DEAD
    }

    @Id
    private UUID id;

    @Column(name = "event_id", nullable = false)
    private UUID eventId;

    @Column(name = "event_type", nullable = false)
    private String eventType;

    @Column(name = "recipient_user_id")
    private UUID recipientUserId;

    @Column(name = "recipient_email", nullable = false)
    private String recipientEmail;

    @Column(nullable = false)
    private String subject;

    @Column(nullable = false)
    private String body;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Status status = Status.PENDING;

    @Column(nullable = false)
    private int attempts;

    @Column(name = "last_error")
    private String lastError;

    @Column(name = "next_attempt_at", nullable = false)
    private Instant nextAttemptAt = Instant.now();

    @Column(name = "is_read", nullable = false)
    private boolean read;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt = Instant.now();

    @Column(name = "sent_at")
    private Instant sentAt;

    protected Notification() {
    }

    public Notification(
            UUID eventId,
            String eventType,
            UUID userId,
            String email,
            String subject,
            String body) {

        this.id = UUID.randomUUID();
        this.eventId = eventId;
        this.eventType = eventType;
        this.recipientUserId = userId;
        this.recipientEmail = email;
        this.subject = subject;
        this.body = body;
    }

    public void markSent() {
        attempts++;
        status = Status.SENT;
        sentAt = Instant.now();
        lastError = null;
    }

    /**
     * Exponential backoff: 20s, 40s, 80s, 160s.
     * After the configured maximum attempts, the notification becomes DEAD.
     */
    public void markFailed(String error, int maxAttempts) {
        if (maxAttempts < 1) {
            throw new IllegalArgumentException("maxAttempts must be at least 1");
        }

        if (status == Status.SENT || status == Status.DEAD) {
            throw new IllegalStateException(
                    "Cannot retry a notification in status " + status);
        }

        attempts++;
        lastError = error == null
                ? "unknown"
                : error.substring(0, Math.min(error.length(), 500));

        if (attempts >= maxAttempts) {
            status = Status.DEAD;
        } else {
            status = Status.FAILED;
            nextAttemptAt = Instant.now().plusSeconds(
                    10L * (1L << Math.min(attempts, 30)));
        }
    }

    public void markRead() {
        read = true;
    }

    public UUID getId() {
        return id;
    }

    public UUID getEventId() {
        return eventId;
    }

    public UUID getRecipientUserId() {
        return recipientUserId;
    }

    public String getRecipientEmail() {
        return recipientEmail;
    }

    public String getEventType() {
        return eventType;
    }

    public String getSubject() {
        return subject;
    }

    public String getBody() {
        return body;
    }

    public Status getStatus() {
        return status;
    }

    public int getAttempts() {
        return attempts;
    }

    public String getLastError() {
        return lastError;
    }

    public Instant getNextAttemptAt() {
        return nextAttemptAt;
    }

    public boolean isRead() {
        return read;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getSentAt() {
        return sentAt;
    }
}