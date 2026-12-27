package com.travexa.expense.money;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.travexa.common.web.ApiException;
import java.math.BigDecimal;
import java.util.*;
import org.junit.jupiter.api.Test;

class MoneyMathTest {

    static UUID id(long n) {
        return new UUID(0, n);
    }

    @Test
    void convertsRupeesToPaiseExactly() {
        assertThat(Money.toMinor(new BigDecimal("1200.50")))
                .isEqualTo(120050);

        assertThat(Money.toMinor(new BigDecimal("0.07")))
                .isEqualTo(7);

        assertThat(Money.fromMinor(120050))
                .isEqualByComparingTo("1200.50");

        assertThatThrownBy(() ->
                Money.toMinor(new BigDecimal("10.005")))
                .isInstanceOf(ApiException.class);
    }

    @Test
    void equalSplitAlwaysAddsUpToTotal() {
        Map<UUID, Long> shares = SplitCalculator.equal(
                100000, List.of(id(1), id(2), id(3)), id(99));

        assertThat(shares.values().stream()
                .mapToLong(Long::longValue).sum())
                .isEqualTo(100000);

        assertThat(shares.values())
                .containsExactlyInAnyOrder(33334L, 33333L, 33333L);
    }

    @Test
    void equalSplitPropertyHoldsForManyInputs() {
        Random random = new Random(7);

        for (int iteration = 0; iteration < 500; iteration++) {
            long total = random.nextInt(1, 10_000_000) + 1;
            int count = random.nextInt(1, 12);

            List<UUID> participants = new ArrayList<>();
            for (int i = 0; i < count; i++) {
                participants.add(id(i + 1));
            }

            Map<UUID, Long> shares = SplitCalculator.equal(
                    total, participants, id(iteration + 100));

            assertThat(shares.values().stream()
                    .mapToLong(Long::longValue).sum())
                    .isEqualTo(total);

            long minimum = shares.values().stream()
                    .mapToLong(Long::longValue).min().orElseThrow();

            long maximum = shares.values().stream()
                    .mapToLong(Long::longValue).max().orElseThrow();

            assertThat(maximum - minimum).isLessThanOrEqualTo(1);
        }
    }

    @Test
    void equalSplitIsDeterministic() {
        List<UUID> participants = List.of(id(1), id(2), id(3));

        assertThat(SplitCalculator.equal(101, participants, id(99)))
                .isEqualTo(SplitCalculator.equal(101, participants, id(99)));
    }

    @Test
    void duplicateParticipantsAreCountedOnlyOnce() {
        Map<UUID, Long> shares = SplitCalculator.equal(
                100, List.of(id(1), id(1), id(2)), id(99));

        assertThat(shares).hasSize(2);
        assertThat(shares.values().stream()
                .mapToLong(Long::longValue).sum()).isEqualTo(100);
    }

    @Test
    void rejectsInvalidEqualSplits() {
        assertThatThrownBy(() ->
                SplitCalculator.equal(0, List.of(id(1)), id(99)))
                .isInstanceOf(ApiException.class);

        assertThatThrownBy(() ->
                SplitCalculator.equal(100, List.of(), id(99)))
                .isInstanceOf(ApiException.class);
    }

    @Test
    void acceptsValidCustomShares() {
        Map<UUID, Long> input = new LinkedHashMap<>();
        input.put(id(1), 6000L);
        input.put(id(2), 4000L);

        assertThat(SplitCalculator.custom(10000, input))
                .isEqualTo(input);
    }

    @Test
    void rejectsCustomSharesWithIncorrectTotal() {
        Map<UUID, Long> shares = Map.of(
                id(1), 6000L,
                id(2), 3000L);

        assertThatThrownBy(() ->
                SplitCalculator.custom(10000, shares))
                .isInstanceOf(ApiException.class);
    }

    @Test
    void rejectsNegativeCustomShares() {
        Map<UUID, Long> shares = Map.of(
                id(1), 11000L,
                id(2), -1000L);

        assertThatThrownBy(() ->
                SplitCalculator.custom(10000, shares))
                .isInstanceOf(ApiException.class);
    }

    @Test
    void rejectsOverflowingCustomShares() {
        Map<UUID, Long> shares = new LinkedHashMap<>();
        shares.put(id(1), Long.MAX_VALUE);
        shares.put(id(2), 1L);

        assertThatThrownBy(() ->
                SplitCalculator.custom(Long.MAX_VALUE, shares))
                .isInstanceOf(ApiException.class);
    }
}
