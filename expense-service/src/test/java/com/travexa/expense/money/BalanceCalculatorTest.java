package com.travexa.expense.money;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class BalanceCalculatorTest {

    private UUID id(long value) {
        return new UUID(0, value);
    }

    @Test
    void calculatesBalancesFromExpenses() {
        var result = BalanceCalculator.compute(
                List.of(id(1), id(2)),
                List.of(new BalanceCalculator.Line(
                        id(1), 10000, Map.of(id(1), 5000L, id(2), 5000L))),
                List.of());

        assertThat(result).containsEntry(id(1), 5000L);
        assertThat(result).containsEntry(id(2), -5000L);
    }

    @Test
    void appliesSettlementsToBalances() {
        var result = BalanceCalculator.compute(
                List.of(id(1), id(2)),
                List.of(new BalanceCalculator.Line(
                        id(1), 10000, Map.of(id(1), 5000L, id(2), 5000L))),
                List.of(new BalanceCalculator.Payment(id(2), id(1), 2000)));

        assertThat(result).containsEntry(id(1), 3000L);
        assertThat(result).containsEntry(id(2), -3000L);
    }

    @Test
    void rejectsExpenseSharesThatDoNotMatchTotal() {
        assertThatThrownBy(() -> BalanceCalculator.compute(
                List.of(id(1), id(2)),
                List.of(new BalanceCalculator.Line(
                        id(1), 10000, Map.of(id(1), 4000L, id(2), 5000L))),
                List.of()))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void rejectsNonMemberTransactions() {
        assertThatThrownBy(() -> BalanceCalculator.compute(
                List.of(id(1)),
                List.of(new BalanceCalculator.Line(
                        id(2), 100, Map.of(id(1), 100L))),
                List.of()))
                .isInstanceOf(IllegalArgumentException.class);
    }
}