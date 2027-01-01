package com.travexa.ai.guard;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class AiGuardTest {

    @Test
    void rejectsThirdConcurrentOperation() throws Exception {
        AiGuard guard = new AiGuard();

        ExecutorService executor = Executors.newFixedThreadPool(2);
        CountDownLatch started = new CountDownLatch(2);
        CountDownLatch release = new CountDownLatch(1);

        try {
            Future<String> first = executor.submit(() ->
                    guard.execute(() -> {
                        started.countDown();
                        awaitRelease(release);
                        return "first";
                    }));

            Future<String> second = executor.submit(() ->
                    guard.execute(() -> {
                        started.countDown();
                        awaitRelease(release);
                        return "second";
                    }));

            assertTrue(started.await(5, TimeUnit.SECONDS),
                    "Both AI operations should acquire permits");

            assertThrows(RuntimeException.class,
                    () -> guard.execute(() -> "third"));

            release.countDown();

            assertEquals("first", first.get(5, TimeUnit.SECONDS));
            assertEquals("second", second.get(5, TimeUnit.SECONDS));

            assertEquals("next", guard.execute(() -> "next"));
        } finally {
            release.countDown();
            executor.shutdownNow();
        }
    }

    @Test
    void releasesPermitWhenOperationThrows() {
        AiGuard guard = new AiGuard();

        assertThrows(IllegalStateException.class,
                () -> guard.execute(() -> {
                    throw new IllegalStateException("Test failure");
                }));

        assertEquals("success", guard.execute(() -> "success"));
    }

    private static void awaitRelease(CountDownLatch release) {
        try {
            if (!release.await(5, TimeUnit.SECONDS)) {
                throw new IllegalStateException("Test release timed out");
            }
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Test interrupted", ex);
        }
    }
}