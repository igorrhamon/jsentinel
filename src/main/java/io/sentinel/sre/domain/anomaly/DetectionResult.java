package io.sentinel.sre.domain.anomaly;

public record DetectionResult(
        AnomalyType anomalyType,
        Double observedValue,
        Double deviationMagnitude,
        Double deviationPercent,
        AnomalyConfidence confidence
) {}
