package io.sentinel.sre.application.violation;

import io.sentinel.sre.domain.evaluation.EvaluationResult;
import io.sentinel.sre.domain.violation.*;
import jakarta.enterprise.context.ApplicationScoped;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.HexFormat;
import java.util.Optional;

@ApplicationScoped
public class EvidenceFactory {

    public ViolationEvidence build(
            EvaluationResult result,
            String serviceId,
            EvidenceType type,
            EvidenceSeverity severity,
            EvidenceConfidence confidence,
            FailureReason failureReason,
            Optional<ErrorBudget> budget,
            Instant evaluationTimestamp) {

        String hash = computeHash(
                result.policyId(),
                result.policyVersion(),
                result.windowStart(),
                result.windowEnd(),
                result.sliId(),
                type.name());

        Instant gapStart = null;
        Instant gapEnd = null;
        if (result.windowStart() != null && !result.windowStart().equals(result.requiredWindowStart())) {
            gapStart = result.requiredWindowStart();
            gapEnd = result.windowStart();
        }

        return new ViolationEvidence(
                type,
                result.policyId(),
                result.policyVersion(),
                serviceId,
                result.sliId(),
                result.windowStart(),
                result.windowEnd(),
                evaluationTimestamp,
                hash,
                severity,
                confidence,
                result.measuredValue(),
                result.targetValue(),
                budget.map(ErrorBudget::consumedPercent).orElse(null),
                budget.map(ErrorBudget::burnRate).orElse(null),
                gapStart,
                gapEnd,
                failureReason);
    }

    private String computeHash(String policyId, String policyVersion,
                                Instant windowStart, Instant windowEnd,
                                String sliId, String evidenceType) {
        String input = policyId + "|" + policyVersion + "|"
                + (windowStart != null ? windowStart.toString() : "null") + "|"
                + (windowEnd != null ? windowEnd.toString() : "null") + "|"
                + sliId + "|" + evidenceType;
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(input.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 not available", e);
        }
    }
}
