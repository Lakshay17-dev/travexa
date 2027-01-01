package com.travexa.ai.guard;

import java.util.function.Supplier;
import java.util.concurrent.Semaphore;

import org.springframework.stereotype.Component;

import com.travexa.common.web.ApiException;

@Component
public class AiGuard {

    private final Semaphore permits = new Semaphore(2);

    public <T> T execute(Supplier<T> operation) {
        if (!permits.tryAcquire()) {
            throw ApiException.tooMany(
                    "AI service is busy. Please try again.");
        }

        try {
            return operation.get();
        } finally {
            permits.release();
        }
    }
}