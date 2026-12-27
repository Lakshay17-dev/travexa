package com.travexa.expense.money;

import com.travexa.common.web.ApiException;
import java.math.BigDecimal;
import java.math.RoundingMode;

public final class Money {

    private Money() {}

    public static long toMinor(BigDecimal amount) {
        if (amount == null) {
            throw ApiException.badRequest("Amount is required");
        }

        try {
            return amount.setScale(2, RoundingMode.UNNECESSARY)
                    .movePointRight(2)
                    .longValueExact();
        } catch (ArithmeticException e) {
            throw ApiException.badRequest(
                    "Amount must have at most 2 decimal places and fit in range");
        }
    }

    public static BigDecimal fromMinor(long minor) {
        return BigDecimal.valueOf(minor, 2);
    }
}
