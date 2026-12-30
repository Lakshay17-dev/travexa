package com.travexa.expense.money;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class SettlementPlannerTest {

    private UUID id(long value) {
        return new UUID(0, value);
    }

    @Test
    void createsMinimumTransferPlanForSingleCreditor() {
        var result = SettlementPlanner.plan(Map.of(
                id(1), 10000L,
                id(2), -3000L,
                id(3), -7000L));

        assertThat(result).hasSize(2);
        assertThat(result).containsExactlyInAnyOrder(
                new SettlementPlanner.Transfer(id(2), id(1), 3000),
                new SettlementPlanner.Transfer(id(3), id(1), 7000));
    }

    @Test
    void settlesMultipleDebtorsAndCreditors() {
        var result = SettlementPlanner.plan(Map.of(
                id(1), 5000L,
                id(2), 5000L,
                id(3), -6000L,
                id(4), -4000L));

        assertThat(result).hasSize(3);

        long total = result.stream()
                .mapToLong(SettlementPlanner.Transfer::amount)
                .sum();

        assertThat(total).isEqualTo(10000);
    }

    @Test
    void returnsEmptyPlanWhenAllBalancesAreZero() {
        assertThat(SettlementPlanner.plan(Map.of(
                id(1), 0L, id(2), 0L))).isEmpty();
    }

    @Test
    void rejectsUnbalancedInput() {
        assertThatThrownBy(() -> SettlementPlanner.plan(Map.of(
                id(1), 1000L, id(2), -500L)))
                .isInstanceOf(IllegalArgumentException.class);
    }
}