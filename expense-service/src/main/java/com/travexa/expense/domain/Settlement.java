package com.travexa.expense.domain;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "settlements")
public class Settlement {

    @Id
    private UUID id;

    @Column(name = "trip_id", nullable = false)
    private UUID tripId;

    @Column(name = "from_user", nullable = false)
    private UUID fromUser;

    @Column(name = "to_user", nullable = false)
    private UUID toUser;

    @Column(name = "amount_minor", nullable = false)
    private long amountMinor;

    @Column(name = "idempotency_key", nullable = false)
    private String idempotencyKey;

    @Column(name = "created_by", nullable = false)
    private UUID createdBy;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt = Instant.now();

    protected Settlement() {
    }

    public Settlement(
            UUID tripId,
            UUID fromUser,
            UUID toUser,
            long amountMinor,
            String key,
            UUID createdBy) {

        this.id = UUID.randomUUID();
        this.tripId = tripId;
        this.fromUser = fromUser;
        this.toUser = toUser;
        this.amountMinor = amountMinor;
        this.idempotencyKey = key;
        this.createdBy = createdBy;
    }

    public UUID getId() {
        return id;
    }

    public UUID getTripId() {
        return tripId;
    }

    public UUID getFromUser() {
        return fromUser;
    }

    public UUID getToUser() {
        return toUser;
    }

    public long getAmountMinor() {
        return amountMinor;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}