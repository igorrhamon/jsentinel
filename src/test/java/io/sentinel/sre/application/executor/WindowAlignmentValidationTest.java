package io.sentinel.sre.application.executor;

import io.sentinel.sre.application.window.WindowBoundary;
import io.sentinel.sre.domain.model.MetricSnapshot;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WindowAlignmentValidationTest {

    private final WindowAlignmentResolver resolver = new WindowAlignmentResolver();

    @Test
    void shouldAcceptOverlappingWindows() {
        WindowBoundary boundary = new WindowBoundary(
                Instant.parse("2026-04-18T11:30:00Z"),
                Instant.parse("2026-04-18T12:00:00Z"),
                Instant.parse("2026-04-18T11:30:00Z"),
                Instant.parse("2026-04-18T12:00:00Z")
        );
        MetricSnapshot snapshot = new MetricSnapshot(
                "prometheus-local",
                Instant.parse("2026-04-18T11:45:00Z"),
                Instant.parse("2026-04-18T12:00:00Z"),
                List.of(),
                List.of(),
                null,
                null,
                "snapshot"
        );

        assertTrue(resolver.isAligned(boundary, snapshot));
    }

    @Test
    void shouldRejectNonOverlappingWindows() {
        WindowBoundary boundary = new WindowBoundary(
                Instant.parse("2026-04-18T11:30:00Z"),
                Instant.parse("2026-04-18T12:00:00Z"),
                Instant.parse("2026-04-18T11:30:00Z"),
                Instant.parse("2026-04-18T12:00:00Z")
        );
        MetricSnapshot snapshot = new MetricSnapshot(
                "prometheus-local",
                Instant.parse("2026-04-18T10:00:00Z"),
                Instant.parse("2026-04-18T10:30:00Z"),
                List.of(),
                List.of(),
                null,
                null,
                "snapshot"
        );

        assertFalse(resolver.isAligned(boundary, snapshot));
    }
}
