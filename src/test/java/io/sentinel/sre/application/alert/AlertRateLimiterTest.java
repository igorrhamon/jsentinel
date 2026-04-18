package io.sentinel.sre.application.alert;

import io.sentinel.sre.domain.policy.RateLimit;
import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AlertRateLimiterTest {

    private final AlertRateLimiter rateLimiter = new AlertRateLimiter();

    @Test
    void shouldAllowDispatchesWithinLimit() {
        RateLimit limit = new RateLimit(2, 60);
        Instant now = Instant.parse("2026-04-18T12:00:00Z");

        assertTrue(rateLimiter.allow("dedup-key", now, limit));
        assertTrue(rateLimiter.allow("dedup-key", now.plusSeconds(10), limit));
    }

    @Test
    void shouldBlockDispatchWhenLimitExceeded() {
        RateLimit limit = new RateLimit(2, 60);
        Instant now = Instant.parse("2026-04-18T12:00:00Z");

        assertTrue(rateLimiter.allow("dedup-key", now, limit));
        assertTrue(rateLimiter.allow("dedup-key", now.plusSeconds(10), limit));
        assertFalse(rateLimiter.allow("dedup-key", now.plusSeconds(20), limit));
    }

    @Test
    void shouldAllowAgainAfterRateWindowExpires() {
        RateLimit limit = new RateLimit(1, 60);
        Instant now = Instant.parse("2026-04-18T12:00:00Z");

        assertTrue(rateLimiter.allow("dedup-key", now, limit));
        assertFalse(rateLimiter.allow("dedup-key", now.plusSeconds(30), limit));
        assertTrue(rateLimiter.allow("dedup-key", now.plusSeconds(61), limit));
    }
}
