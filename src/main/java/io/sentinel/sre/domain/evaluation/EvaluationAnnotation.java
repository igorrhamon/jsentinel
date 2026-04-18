package io.sentinel.sre.domain.evaluation;

import java.time.Instant;
import java.util.Map;

public record EvaluationAnnotation(
        AnnotationType type,
        String message,
        Instant availableWindowStart,
        Instant availableWindowEnd,
        Map<String, String> detail
) {
}
