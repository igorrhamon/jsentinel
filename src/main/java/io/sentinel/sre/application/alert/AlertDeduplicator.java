package io.sentinel.sre.application.alert;

import jakarta.enterprise.context.ApplicationScoped;

import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

@ApplicationScoped
public class AlertDeduplicator {

    private final Map<String, AlertDeduplicationRecord> records = new ConcurrentHashMap<>();

    public boolean isSuppressed(String dedupKey, Instant now) {
        AlertDeduplicationRecord record = records.get(dedupKey);
        return record != null && now.isBefore(record.suppressedUntil());
    }

    public void recordDispatch(String dedupKey, Instant windowStart, Instant now, long suppressionWindowSeconds) {
        cleanupExpired(now);
        records.compute(dedupKey, (key, existing) -> {
            Instant suppressedUntil = now.plusSeconds(suppressionWindowSeconds);
            if (existing == null || !now.isBefore(existing.suppressedUntil())) {
                return new AlertDeduplicationRecord(dedupKey, now, windowStart, suppressedUntil, 1);
            }
            return new AlertDeduplicationRecord(
                    dedupKey,
                    existing.firstDispatchedAt(),
                    existing.windowStart(),
                    suppressedUntil,
                    existing.dispatchCount() + 1
            );
        });
    }

    public Optional<AlertDeduplicationRecord> find(String dedupKey) {
        return Optional.ofNullable(records.get(dedupKey));
    }

    public void cleanupExpired(Instant now) {
        records.entrySet().removeIf(entry -> !now.isBefore(entry.getValue().suppressedUntil()));
    }
}
