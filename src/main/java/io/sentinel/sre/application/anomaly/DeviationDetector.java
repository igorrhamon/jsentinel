package io.sentinel.sre.application.anomaly;

import io.sentinel.sre.domain.anomaly.AnomalyConfidence;
import io.sentinel.sre.domain.anomaly.AnomalyType;
import io.sentinel.sre.domain.anomaly.BaselineStats;
import io.sentinel.sre.domain.anomaly.DetectionResult;
import jakarta.enterprise.context.ApplicationScoped;

@ApplicationScoped
public class DeviationDetector {

    public DetectionResult detect(double[] detectionSamples, BaselineStats baseline, AnomalyDetectionRule rule) {
        AnomalyConfidence confidence = baseline.confidence(rule.minSampleCount());
        if (confidence == AnomalyConfidence.INCONCLUSIVE || detectionSamples.length == 0) {
            return new DetectionResult(AnomalyType.NO_ANOMALY, null, null, null, AnomalyConfidence.INCONCLUSIVE);
        }

        double sum = 0;
        for (double s : detectionSamples) sum += s;
        double detectionMean = sum / detectionSamples.length;

        double baselineMean = baseline.mean();
        int minDuration = rule.minDurationSamples() != null ? rule.minDurationSamples() : 1;
        int m = detectionSamples.length;

        if (baselineMean == 0.0) {
            // fallback to absolute threshold
            Double absThreshold = rule.absoluteDeviationThreshold();
            if (absThreshold == null) {
                return new DetectionResult(AnomalyType.NO_ANOMALY, detectionMean, null, null, AnomalyConfidence.INCONCLUSIVE);
            }
            double absDeviation = Math.abs(detectionMean);
            if (absDeviation > absThreshold && m >= minDuration) {
                return new DetectionResult(AnomalyType.SUSTAINED_DEVIATION, detectionMean, absDeviation, null, confidence);
            }
            return new DetectionResult(AnomalyType.NO_ANOMALY, detectionMean, absDeviation, null, confidence);
        }

        double deviationMagnitude = Math.abs(detectionMean - baselineMean);
        double deviationPercent = (deviationMagnitude / Math.abs(baselineMean)) * 100.0;
        Double deviationThreshold = rule.deviationThresholdPercent();

        if (deviationThreshold != null && deviationPercent > deviationThreshold && m >= minDuration) {
            return new DetectionResult(AnomalyType.SUSTAINED_DEVIATION, detectionMean, deviationMagnitude, deviationPercent, confidence);
        }
        return new DetectionResult(AnomalyType.NO_ANOMALY, detectionMean, deviationMagnitude, deviationPercent, confidence);
    }
}
