package com.travexa.expense.web;

import com.travexa.expense.domain.Settlement;
import com.travexa.expense.money.Money;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public final class SettlementDtos {

    private SettlementDtos() {}

    public record SettlementRequest(
            @NotNull UUID fromUser,
            @NotNull UUID toUser,
            @NotNull @DecimalMin("0.01") BigDecimal amount) {}

    public record SettlementResponse(
            UUID id,
            UUID fromUser,
            UUID toUser,
            BigDecimal amount,
            Instant createdAt) {

        public static SettlementResponse of(Settlement settlement) {
            return new SettlementResponse(
                    settlement.getId(),
                    settlement.getFromUser(),
                    settlement.getToUser(),
                    Money.fromMinor(settlement.getAmountMinor()),
                    settlement.getCreatedAt());
        }
    }

    public record BalanceResponse(
            UUID userId,
            String name,
            BigDecimal balance) {}

    public record TransferResponse(
            UUID fromUser,
            String fromName,
            UUID toUser,
            String toName,
            BigDecimal amount) {}
}