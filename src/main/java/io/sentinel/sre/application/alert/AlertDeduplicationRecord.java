package io.sentinel.sre.application.alert;

import java.time.Instant;

public record AlertDeduplicationRecord(
        String dedupKey,
        Instant firstDispatchedAt,
        Instant windowStart,
        Instant suppressedUntil,
        int dispatchCount
) {
}
