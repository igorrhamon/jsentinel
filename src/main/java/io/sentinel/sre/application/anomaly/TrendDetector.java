package io.sentinel.sre.application.anomaly;

import io.sentinel.sre.domain.anomaly.AnomalyConfidence;
import io.sentinel.sre.domain.anomaly.AnomalyType;
import io.sentinel.sre.domain.anomaly.BaselineStats;
import io.sentinel.sre.domain.anomaly.DetectionResult;
import jakarta.enterprise.context.ApplicationScoped;

@ApplicationScoped
public class TrendDetector {

    public DetectionResult detect(double[] detectionSamples, BaselineStats baseline, AnomalyDetectionRule rule) {
        AnomalyConfidence confidence = baseline.confidence(rule.minSampleCount());
        if (confidence == AnomalyConfidence.INCONCLUSIVE) {
            return new DetectionResult(AnomalyType.NO_ANOMALY, null, null, null, AnomalyConfidence.INCONCLUSIVE);
        }
        if (detectionSamples.length < 2) {
            return new DetectionResult(AnomalyType.NO_ANOMALY, null, null, null, AnomalyConfidence.INCONCLUSIVE);
        }

        double scrapeInterval = rule.scrapeIntervalSeconds();
        double slopeThreshold = rule.trendSlopeThreshold();
        int minRun = rule.minDurationSamples() != null ? rule.minDurationSamples() : 1;

        double[] slopes = new double[detectionSamples.length - 1];
        for (int i = 0; i < slopes.length; i++) {
            slopes[i] = (detectionSamples[i + 1] - detectionSamples[i]) / scrapeInterval;
        }

        double maxAbsSlope = 0;
        for (double slope : slopes) {
            if (Math.abs(slope) > maxAbsSlope) maxAbsSlope = Math.abs(slope);
        }

        int maxConsecutive = 0;
        int current = 0;
        for (double slope : slopes) {
            if (Math.abs(slope) > slopeThreshold) {
                current++;
                if (current > maxConsecutive) maxConsecutive = current;
            } else {
                current = 0;
            }
        }

        boolean isTrendChange = maxConsecutive >= minRun;
        AnomalyType type = isTrendChange ? AnomalyType.TREND_CHANGE : AnomalyType.NO_ANOMALY;
        return new DetectionResult(type, maxAbsSlope, null, null, confidence);
    }
}
