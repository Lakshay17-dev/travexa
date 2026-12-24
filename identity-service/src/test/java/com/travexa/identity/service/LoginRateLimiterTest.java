package com.travexa.identity.service;

import com.travexa.common.web.ApiException;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class LoginRateLimiterTest {

    private final LoginRateLimiter limiter = new LoginRateLimiter();

    @Test
    void shouldAllowFiveAttempts() {
        String key = "127.0.0.1|user@example.com";

        for (int i = 0; i < 5; i++) {
            assertDoesNotThrow(() -> limiter.check(key));
        }
    }

    @Test
    void shouldBlockSixthAttemptWithinWindow() {
        String key = "127.0.0.1|user@example.com";

        for (int i = 0; i < 5; i++) {
            limiter.check(key);
        }

        assertThrows(ApiException.class, () -> limiter.check(key));
    }

    @Test
    void resetShouldAllowAttemptsAgain() {
        String key = "127.0.0.1|user@example.com";

        for (int i = 0; i < 5; i++) {
            limiter.check(key);
        }

        assertThrows(ApiException.class, () -> limiter.check(key));

        limiter.reset(key);

        assertDoesNotThrow(() -> limiter.check(key));
    }

    @Test
    void shouldTrackDifferentKeysSeparately() {
        for (int i = 0; i < 5; i++) {
            limiter.check("127.0.0.1|first@example.com");
        }

        assertDoesNotThrow(
                () -> limiter.check("127.0.0.1|second@example.com")
        );
    }
}
