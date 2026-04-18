package io.sentinel.sre.application.window;

import java.time.Instant;

public record WindowBoundary(
        Instant start,
        Instant end,
        Instant requiredStart,
        Instant requiredEnd
) {
}
