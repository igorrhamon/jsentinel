package io.sentinel.sre.infrastructure.config;

import java.nio.file.Path;
import java.time.Instant;

public record PolicyReloadEvent(
        Path changedPath,
        Instant detectedAt
) {
}
