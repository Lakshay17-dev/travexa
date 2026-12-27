package com.travexa.expense.money;

import com.travexa.common.web.ApiException;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public final class SplitCalculator {

    private SplitCalculator() {}

    public static Map<UUID, Long> equal(
            long total, Collection<UUID> participants, UUID seed) {

        if (total <= 0) {
            throw ApiException.badRequest("Amount must be positive");
        }

        if (participants == null || seed == null) {
            throw ApiException.badRequest("Participants and seed are required");
        }

        List<UUID> ids = participants.stream()
                .distinct()
                .sorted()
                .toList();

        if (ids.isEmpty()) {
            throw ApiException.badRequest(
                    "At least one participant is required");
        }

        int n = ids.size();
        long base = total / n;
        int remainder = (int) (total % n);
        int start = Math.floorMod(seed.hashCode(), n);

        Map<UUID, Long> shares = new LinkedHashMap<>();

        for (int i = 0; i < n; i++) {
            int offset = Math.floorMod(i - start, n);
            shares.put(ids.get(i),
                    base + (offset < remainder ? 1 : 0));
        }

        return shares;
    }

    public static Map<UUID, Long> custom(
            long total, Map<UUID, Long> shares) {

        if (total <= 0) {
            throw ApiException.badRequest("Amount must be positive");
        }

        if (shares == null || shares.isEmpty()) {
            throw ApiException.badRequest("Shares are required");
        }

        long sum = 0;

        for (Map.Entry<UUID, Long> entry : shares.entrySet()) {
            Long share = entry.getValue();

            if (entry.getKey() == null || share == null) {
                throw ApiException.badRequest(
                        "Share participants and amounts are required");
            }

            if (share < 0) {
                throw ApiException.badRequest(
                        "A share cannot be negative");
            }

            try {
                sum = Math.addExact(sum, share);
            } catch (ArithmeticException e) {
                throw ApiException.badRequest(
                        "Total shares exceed the supported amount range");
            }
        }

        if (sum != total) {
            throw ApiException.badRequest(
                    "Shares add up to " + Money.fromMinor(sum)
                    + " but the amount is " + Money.fromMinor(total));
        }

        return new LinkedHashMap<>(shares);
    }
}
