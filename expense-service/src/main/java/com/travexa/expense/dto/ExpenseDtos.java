package com.travexa.expense.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public final class ExpenseDtos {

    private ExpenseDtos() {
    }

    public enum SplitType {
        EQUAL,
        CUSTOM
    }

    public record ExpenseRequest(
            @NotBlank
            @Size(max = 200)
            String description,

            @NotNull
            @DecimalMin("0.01")
            BigDecimal amount,

            @NotNull
            UUID paidBy,

            @NotNull
            SplitType splitType,

            List<UUID> participants,

            Map<UUID, BigDecimal> shares,

            Long version
    ) {
    }

    public record SplitResponse(
            UUID userId,
            BigDecimal share
    ) {
    }

    public record ExpenseResponse(
            UUID id,
            String description,
            BigDecimal amount,
            UUID paidBy,
            UUID createdBy,
            Instant createdAt,
            Long version,
            List<SplitResponse> splits
    ) {
    }
}