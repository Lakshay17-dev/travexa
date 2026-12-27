package com.travexa.expense.domain;

import jakarta.persistence.*;
import java.util.UUID;

@Entity
@Table(name = "expense_splits")
public class ExpenseSplit {

    @Id
    private UUID id;

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Column(name = "share_minor", nullable = false)
    private long shareMinor;

    protected ExpenseSplit() {
    }

    public ExpenseSplit(UUID userId, long shareMinor) {
        this.id = UUID.randomUUID();
        this.userId = userId;
        this.shareMinor = shareMinor;
    }

    public UUID getUserId() {
        return userId;
    }

    public long getShareMinor() {
        return shareMinor;
    }
}