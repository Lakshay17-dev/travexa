package com.travexa.expense.domain;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.hibernate.annotations.BatchSize;

@Entity
@Table(name = "expenses")
public class Expense {

    @Id
    private UUID id;

    @Column(name = "trip_id", nullable = false)
    private UUID tripId;

    @Column(name = "paid_by", nullable = false)
    private UUID paidBy;

    @Column(nullable = false, length = 200)
    private String description;

    @Column(name = "amount_minor", nullable = false)
    private long amountMinor;

    @Column(name = "created_by", nullable = false)
    private UUID createdBy;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt = Instant.now();

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt = Instant.now();

    @Version
    private Long version;

    @OneToMany(cascade = CascadeType.ALL, orphanRemoval = true)
    @JoinColumn(name = "expense_id", nullable = false)
    @BatchSize(size = 50)
    private List<ExpenseSplit> splits = new ArrayList<>();

    protected Expense() {
    }

    public Expense(
            UUID tripId,
            UUID paidBy,
            String description,
            long amountMinor,
            UUID createdBy) {

        this.id = UUID.randomUUID();
        this.tripId = tripId;
        this.paidBy = paidBy;
        this.description = description;
        this.amountMinor = amountMinor;
        this.createdBy = createdBy;
    }

    public void apply(UUID paidBy, String description, long amountMinor) {
        this.paidBy = paidBy;
        this.description = description;
        this.amountMinor = amountMinor;
        this.updatedAt = Instant.now();
    }

    public void replaceSplits(Map<UUID, Long> shares) {
        splits.clear();
        shares.forEach((user, share) ->
                splits.add(new ExpenseSplit(user, share)));
    }

    public UUID getId() {
        return id;
    }

    public UUID getTripId() {
        return tripId;
    }

    public UUID getPaidBy() {
        return paidBy;
    }

    public String getDescription() {
        return description;
    }

    public long getAmountMinor() {
        return amountMinor;
    }

    public UUID getCreatedBy() {
        return createdBy;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public Long getVersion() {
        return version;
    }

    public List<ExpenseSplit> getSplits() {
        return splits;
    }
}