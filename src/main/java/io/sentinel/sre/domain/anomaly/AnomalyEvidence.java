package io.sentinel.sre.domain.anomaly;

import java.time.Instant;
import java.util.List;

public record AnomalyEvidence(
        AnomalyType anomalyType,
        String metricName,
        String detectionRuleId,
        Instant detectionWindowStart,
        Instant detectionWindowEnd,
        Instant baselineWindowStart,
        Instant baselineWindowEnd,
        Instant evaluationTimestamp,
        String traceabilityHash,
        Double observedValue,
        Double baselineValue,
        Double deviationMagnitude,
        Double deviationPercent,
        AnomalySeverity severity,
        AnomalyConfidence confidence,
        List<AnomalyType> contributingAnomalyTypes
) {}
