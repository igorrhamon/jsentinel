package io.sentinel.sre.application.window;

import io.sentinel.sre.domain.policy.WindowSpec;
import io.sentinel.sre.domain.policy.enums.WindowType;
import jakarta.enterprise.context.ApplicationScoped;

import java.time.Instant;
import java.util.Objects;

@ApplicationScoped
public class WindowManager {

    public WindowBoundary computeBoundary(WindowSpec windowSpec, Instant referenceTimestamp) {
        Objects.requireNonNull(windowSpec, "windowSpec must not be null");
        Objects.requireNonNull(referenceTimestamp, "referenceTimestamp must not be null");

        Instant requiredEnd = referenceTimestamp;
        Instant requiredStart = referenceTimestamp.minusSeconds(windowSpec.sizeSeconds());

        if (windowSpec.type() == WindowType.ROLLING) {
            return new WindowBoundary(requiredStart, requiredEnd, requiredStart, requiredEnd);
        }

        long size = windowSpec.sizeSeconds();
        long refSec = referenceTimestamp.getEpochSecond();
        long alignedEndSec = refSec - (refSec % size);
        Instant alignedEnd = Instant.ofEpochSecond(alignedEndSec);
        Instant alignedStart = alignedEnd.minusSeconds(size);

        return new WindowBoundary(alignedStart, alignedEnd, requiredStart, requiredEnd);
    }
}
