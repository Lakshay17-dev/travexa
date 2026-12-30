package com.travexa.expense.money;

import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public final class BalanceCalculator {

    private BalanceCalculator() {}

    public record Line(UUID paidBy, long amountMinor, Map<UUID, Long> shares) {}
    public record Payment(UUID fromUser, UUID toUser, long amountMinor) {}

    public static Map<UUID, Long> compute(
            Collection<UUID> memberIds,
            Collection<Line> expenses,
            Collection<Payment> payments) {

        Map<UUID, Long> balances = new HashMap<>();
        memberIds.forEach(id -> balances.put(id, 0L));

        for (Line expense : expenses) {
            requireMember(balances, expense.paidBy());

            balances.compute(expense.paidBy(),
                    (id, value) -> Math.addExact(value, expense.amountMinor()));

            long splitTotal = 0L;

            for (var share : expense.shares().entrySet()) {
                requireMember(balances, share.getKey());

                if (share.getValue() < 0) {
                    throw new IllegalArgumentException("Negative expense share");
                }

                splitTotal = Math.addExact(splitTotal, share.getValue());

                balances.compute(share.getKey(),
                        (id, value) -> Math.subtractExact(value, share.getValue()));
            }

            if (splitTotal != expense.amountMinor()) {
                throw new IllegalArgumentException(
                        "Expense shares must equal the expense amount");
            }
        }

        for (Payment payment : payments) {
            requireMember(balances, payment.fromUser());
            requireMember(balances, payment.toUser());

            if (payment.amountMinor() <= 0 ||
                    payment.fromUser().equals(payment.toUser())) {
                throw new IllegalArgumentException("Invalid settlement payment");
            }

            balances.compute(payment.fromUser(),
                    (id, value) -> Math.addExact(value, payment.amountMinor()));

            balances.compute(payment.toUser(),
                    (id, value) -> Math.subtractExact(value, payment.amountMinor()));
        }

        return Map.copyOf(balances);
    }

    private static void requireMember(Map<UUID, Long> balances, UUID userId) {
        if (!balances.containsKey(userId)) {
            throw new IllegalArgumentException("Transaction contains a non-member");
        }
    }
}