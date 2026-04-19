package io.sentinel.sre.application.anomaly;

import io.sentinel.sre.domain.anomaly.AnomalyEvidence;
import io.sentinel.sre.domain.anomaly.AnomalyType;
import io.sentinel.sre.domain.anomaly.BaselineStats;
import jakarta.enterprise.context.ApplicationScoped;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.Arrays;
import java.util.HexFormat;
import java.util.List;

@ApplicationScoped
public class AnomalyEvidenceFactory {

    public AnomalyEvidence build(
            AnomalyDetectionRule rule,
            AnomalyClassifier.Classification classification,
            BaselineStats baseline,
            double[] detectionSamples,
            Instant detectionStart,
            Instant detectionEnd,
            Instant evaluationTimestamp) {

        String baselineHash = hashBaseline(baseline);
        String hash = computeHash(
                rule.metricQuery(), rule.ruleId(),
                detectionStart, detectionEnd, baselineHash);

        Double baselineValue = baseline.sampleCount() > 0 ? baseline.mean() : null;

        AnomalyClassifier.Classification cls = classification;
        Double observedValue = null;
        Double devMag = null;
        Double devPct = null;

        if (cls.primary() != AnomalyType.NO_ANOMALY
                && cls.confidence() != io.sentinel.sre.domain.anomaly.AnomalyConfidence.INCONCLUSIVE) {
            // fetch first anomaly result's observedValue from classification (stored in primary)
            // We reconstruct from the classification; the factory receives completed classification
            observedValue = null; // filled by agent which passes DetectionResult
            devMag = null;
            devPct = null;
        }

        List<AnomalyType> contributing = cls.contributing() != null ? cls.contributing() : List.of();

        return new AnomalyEvidence(
                cls.primary(),
                rule.metricQuery(),
                rule.ruleId(),
                detectionStart,
                detectionEnd,
                baseline.windowStart(),
                baseline.windowEnd(),
                evaluationTimestamp,
                hash,
                observedValue,
                baselineValue,
                devMag,
                devPct,
                cls.severity(),
                cls.confidence(),
                contributing);
    }

    public AnomalyEvidence buildFromResult(
            AnomalyDetectionRule rule,
            AnomalyClassifier.Classification classification,
            io.sentinel.sre.domain.anomaly.DetectionResult primaryResult,
            BaselineStats baseline,
            Instant detectionStart,
            Instant detectionEnd,
            Instant evaluationTimestamp) {

        String baselineHash = hashBaseline(baseline);
        String hash = computeHash(
                rule.metricQuery(), rule.ruleId(),
                detectionStart, detectionEnd, baselineHash);

        Double baselineValue = baseline.sampleCount() > 0 ? baseline.mean() : null;
        List<AnomalyType> contributing = classification.contributing() != null
                ? classification.contributing() : List.of();

        return new AnomalyEvidence(
                classification.primary(),
                rule.metricQuery(),
                rule.ruleId(),
                detectionStart,
                detectionEnd,
                baseline.windowStart(),
                baseline.windowEnd(),
                evaluationTimestamp,
                hash,
                primaryResult.observedValue(),
                baselineValue,
                primaryResult.deviationMagnitude(),
                primaryResult.deviationPercent(),
                classification.severity(),
                classification.confidence(),
                contributing);
    }

    private String hashBaseline(BaselineStats baseline) {
        String input = baseline.mean() + "|" + baseline.stddev() + "|" + baseline.sampleCount();
        return sha256(input);
    }

    private String computeHash(String metricName, String ruleId,
                               Instant detectionStart, Instant detectionEnd,
                               String baselineHash) {
        String input = metricName + "|" + ruleId + "|"
                + (detectionStart != null ? detectionStart.toString() : "null") + "|"
                + (detectionEnd != null ? detectionEnd.toString() : "null") + "|"
                + baselineHash;
        return "sha256:" + sha256(input);
    }

    private String sha256(String input) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(input.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 unavailable", e);
        }
    }
}
