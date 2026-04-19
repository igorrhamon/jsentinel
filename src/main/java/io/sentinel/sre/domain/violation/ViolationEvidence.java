package io.sentinel.sre.domain.violation;

import java.time.Instant;

public record ViolationEvidence(
        EvidenceType evidenceType,
        String policyId,
        String policyVersion,
        String serviceId,
        String sliId,
        Instant evaluationWindowStart,
        Instant evaluationWindowEnd,
        Instant evaluationTimestamp,
        String traceabilityHash,
        EvidenceSeverity severity,
        EvidenceConfidence confidence,
        Double metricValue,
        double sloTarget,
        Double errorBudgetConsumedPercent,
        Double burnRate,
        Instant dataGapStart,
        Instant dataGapEnd,
        FailureReason failureReason
) {
}
