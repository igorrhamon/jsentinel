package io.sentinel.sre.domain.evaluation;

import io.sentinel.sre.domain.policy.enums.SliType;

import java.time.Instant;
import java.util.List;

public record EvaluationResult(
        String policyId,
        String policyVersion,
        String sliId,
        SliType sliType,
        Instant referenceTimestamp,
        Instant windowStart,
        Instant windowEnd,
        Instant requiredWindowStart,
        Instant requiredWindowEnd,
        Double measuredValue,
        double targetValue,
        EvaluationStatus status,
        String traceabilityHash,
        List<EvaluationAnnotation> annotations,
        NormalizationRecord normalization
) {
}
