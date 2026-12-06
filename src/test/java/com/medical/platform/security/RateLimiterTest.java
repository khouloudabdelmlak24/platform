package com.medical.platform.security;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RateLimiterTest {

    private final RateLimiter limiter = new RateLimiter(3, 60_000);

    @Test
    void allowsUpToTheMaximumThenBlocks() {
        for (int i = 0; i < 3; i++) {
            assertTrue(limiter.tryAcquire("1.1.1.1", 0).allowed());
        }

        RateLimiter.Decision blocked = limiter.tryAcquire("1.1.1.1", 0);

        assertFalse(blocked.allowed());
        assertEquals(60, blocked.retryAfterSeconds());
    }

    @Test
    void retryAfterShrinksAsTheWindowAdvances() {
        for (int i = 0; i < 3; i++) {
            limiter.tryAcquire("1.1.1.1", 0);
        }

        RateLimiter.Decision blocked = limiter.tryAcquire("1.1.1.1", 45_000);

        assertFalse(blocked.allowed());
        assertEquals(15, blocked.retryAfterSeconds());
    }

    @Test
    void allowsAgainOnceTheWindowIsOver() {
        for (int i = 0; i < 4; i++) {
            limiter.tryAcquire("1.1.1.1", 0);
        }

        assertTrue(limiter.tryAcquire("1.1.1.1", 60_000).allowed());
    }

    @Test
    void eachAddressHasItsOwnCounter() {
        for (int i = 0; i < 4; i++) {
            limiter.tryAcquire("1.1.1.1", 0);
        }

        assertTrue(limiter.tryAcquire("2.2.2.2", 0).allowed());
    }
}