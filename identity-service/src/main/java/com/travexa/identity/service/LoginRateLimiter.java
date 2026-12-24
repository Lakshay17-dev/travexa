package com.travexa.identity.service;

import com.travexa.common.web.ApiException;

import org.springframework.stereotype.Component;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Component
public class LoginRateLimiter {

    private static final int MAX_ATTEMPTS = 5;
    private static final long WINDOW_MS = 60_000;

    private final Map<String, Deque<Long>> attempts =
            new ConcurrentHashMap<>();

    public void check(String key) {
        long now = System.currentTimeMillis();

        Deque<Long> queue = attempts.computeIfAbsent(
                key,
                ignored -> new ArrayDeque<>()
        );

        synchronized (queue) {
            while (!queue.isEmpty()
                    && now - queue.peekFirst() > WINDOW_MS) {
                queue.pollFirst();
            }

            if (queue.size() >= MAX_ATTEMPTS) {
                throw ApiException.tooMany(
                        "Too many attempts. Try again in a minute."
                );
            }

            queue.addLast(now);
        }
    }

    public void reset(String key) {
        attempts.remove(key);
    }
}
