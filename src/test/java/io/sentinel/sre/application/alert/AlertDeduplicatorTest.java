package io.sentinel.sre.application.alert;

import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AlertDeduplicatorTest {

    private final AlertDeduplicator deduplicator = new AlertDeduplicator();

    @Test
    void shouldSuppressRepeatedAlertInsideWindow() {
        Instant now = Instant.parse("2026-04-18T12:00:00Z");
        String dedupKey = "policy=checkout|window=2026-04-18T11:30:00Z";

        assertFalse(deduplicator.isSuppressed(dedupKey, now));

        deduplicator.recordDispatch(dedupKey, Instant.parse("2026-04-18T11:30:00Z"), now, 1800);

        assertTrue(deduplicator.isSuppressed(dedupKey, now.plusSeconds(60)));
    }

    @Test
    void shouldAllowAlertAfterSuppressionExpires() {
        Instant now = Instant.parse("2026-04-18T12:00:00Z");
        String dedupKey = "policy=checkout|window=2026-04-18T11:30:00Z";

        deduplicator.recordDispatch(dedupKey, Instant.parse("2026-04-18T11:30:00Z"), now, 60);

        assertFalse(deduplicator.isSuppressed(dedupKey, now.plusSeconds(61)));
    }
}
