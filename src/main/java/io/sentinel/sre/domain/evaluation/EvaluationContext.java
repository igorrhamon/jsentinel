package io.sentinel.sre.domain.evaluation;

import java.time.Instant;

public record EvaluationContext(
        Instant referenceTimestamp
) {
}
