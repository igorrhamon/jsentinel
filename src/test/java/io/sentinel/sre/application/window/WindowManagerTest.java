package io.sentinel.sre.application.window;

import io.sentinel.sre.domain.policy.WindowSpec;
import io.sentinel.sre.domain.policy.enums.WindowAlignment;
import io.sentinel.sre.domain.policy.enums.WindowType;
import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.assertEquals;

class WindowManagerTest {

    private final WindowManager windowManager = new WindowManager();

    @Test
    void shouldComputeRollingWindowBoundaries() {
        Instant reference = Instant.parse("2026-04-18T12:00:00Z");
        WindowSpec windowSpec = new WindowSpec(WindowType.ROLLING, 1800, WindowAlignment.POLICY_ALIGNED, 120, 0.9);

        WindowBoundary boundary = windowManager.computeBoundary(windowSpec, reference);

        assertEquals(Instant.parse("2026-04-18T11:30:00Z"), boundary.start());
        assertEquals(Instant.parse("2026-04-18T12:00:00Z"), boundary.end());
        assertEquals(boundary.start(), boundary.requiredStart());
        assertEquals(boundary.end(), boundary.requiredEnd());
    }

    @Test
    void shouldComputeTumblingWindowBoundaries() {
        Instant reference = Instant.parse("2026-04-18T12:07:35Z");
        WindowSpec windowSpec = new WindowSpec(WindowType.TUMBLING, 300, WindowAlignment.CALENDAR_ALIGNED, 120, null);

        WindowBoundary boundary = windowManager.computeBoundary(windowSpec, reference);

        assertEquals(Instant.parse("2026-04-18T12:00:00Z"), boundary.start());
        assertEquals(Instant.parse("2026-04-18T12:05:00Z"), boundary.end());
    }
}
