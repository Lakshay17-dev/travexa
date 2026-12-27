package com.travexa.expense.domain;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "trip_ledgers")
public class TripLedger {

    @Id
    @Column(name = "trip_id")
    private UUID tripId;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt = Instant.now();

    protected TripLedger() {
    }

    public UUID getTripId() {
        return tripId;
    }
}