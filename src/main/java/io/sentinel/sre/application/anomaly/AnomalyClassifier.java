package io.sentinel.sre.application.anomaly;

import io.sentinel.sre.domain.anomaly.AnomalyConfidence;
import io.sentinel.sre.domain.anomaly.AnomalySeverity;
import io.sentinel.sre.domain.anomaly.AnomalyType;
import io.sentinel.sre.domain.anomaly.DetectionResult;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

class AnomalyClassifier {

    record Classification(
            AnomalyType primary,
            List<AnomalyType> contributing,
            AnomalySeverity severity,
            AnomalyConfidence confidence
    ) {}

    Classification classify(List<DetectionResult> results, AnomalyDetectionRule rule) {
        List<DetectionResult> anomalies = results.stream()
                .filter(r -> r.anomalyType() != AnomalyType.NO_ANOMALY)
                .sorted(Comparator.comparingDouble(r -> -severityScore(r, rule)))
                .toList();

        if (anomalies.isEmpty()) {
            boolean allInconclusive = results.stream()
                    .allMatch(r -> r.confidence() == AnomalyConfidence.INCONCLUSIVE);
            AnomalyConfidence conf = allInconclusive ? AnomalyConfidence.INCONCLUSIVE : AnomalyConfidence.FULL;
            return new Classification(AnomalyType.NO_ANOMALY, List.of(), AnomalySeverity.NONE, conf);
        }

        DetectionResult primary = anomalies.get(0);
        List<AnomalyType> contributing = new ArrayList<>();
        for (int i = 1; i < anomalies.size(); i++) {
            contributing.add(anomalies.get(i).anomalyType());
        }

        AnomalySeverity severity = classifySeverity(primary.deviationPercent(), rule);
        AnomalyConfidence confidence = primary.confidence();
        if (confidence == AnomalyConfidence.INCONCLUSIVE) severity = AnomalySeverity.NONE;

        return new Classification(primary.anomalyType(), contributing, severity, confidence);
    }

    private double severityScore(DetectionResult r, AnomalyDetectionRule rule) {
        if (r.deviationPercent() == null) return 0;
        return r.deviationPercent();
    }

    private AnomalySeverity classifySeverity(Double deviationPercent, AnomalyDetectionRule rule) {
        if (deviationPercent == null) return AnomalySeverity.LOW;
        if (deviationPercent >= rule.criticalThresholdPercent()) return AnomalySeverity.CRITICAL;
        if (deviationPercent >= rule.highThresholdPercent()) return AnomalySeverity.HIGH;
        if (deviationPercent >= rule.mediumThresholdPercent()) return AnomalySeverity.MEDIUM;
        return AnomalySeverity.LOW;
    }
}
