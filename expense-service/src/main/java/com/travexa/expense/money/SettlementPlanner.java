package com.travexa.expense.money;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public final class SettlementPlanner {

    private SettlementPlanner() {}

    public record Transfer(UUID from, UUID to, long amount) {}

    public static List<Transfer> plan(Map<UUID, Long> balances) {

        List<Account> debtors = new ArrayList<>();
        List<Account> creditors = new ArrayList<>();

        balances.forEach((id, balance) -> {
            if (balance < 0) {
                debtors.add(new Account(id, Math.negateExact(balance)));
            } else if (balance > 0) {
                creditors.add(new Account(id, balance));
            }
        });

        Comparator<Account> order = Comparator.comparing(Account::id);
        debtors.sort(order);
        creditors.sort(order);

        long debtorTotal = debtors.stream()
                .mapToLong(Account::amount)
                .reduce(0L, Math::addExact);

        long creditorTotal = creditors.stream()
                .mapToLong(Account::amount)
                .reduce(0L, Math::addExact);

        if (debtorTotal != creditorTotal) {
            throw new IllegalArgumentException("Balances must sum to zero");
        }

        List<Transfer> transfers = new ArrayList<>();
        int debtorIndex = 0;
        int creditorIndex = 0;

        while (debtorIndex < debtors.size()
                && creditorIndex < creditors.size()) {

            Account debtor = debtors.get(debtorIndex);
            Account creditor = creditors.get(creditorIndex);

            long amount = Math.min(debtor.amount(), creditor.amount());

            if (amount > 0) {
                transfers.add(new Transfer(debtor.id(), creditor.id(), amount));
            }

            debtors.set(debtorIndex,
                    new Account(debtor.id(), debtor.amount() - amount));
            creditors.set(creditorIndex,
                    new Account(creditor.id(), creditor.amount() - amount));

            if (debtor.amount() == amount) {
                debtorIndex++;
            }

            if (creditor.amount() == amount) {
                creditorIndex++;
            }
        }

        return List.copyOf(transfers);
    }

    private record Account(UUID id, long amount) {}
}