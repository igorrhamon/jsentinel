package io.sentinel.sre.application.anomaly;

import io.sentinel.sre.domain.anomaly.AnomalyConfidence;
import io.sentinel.sre.domain.anomaly.AnomalyType;
import io.sentinel.sre.domain.anomaly.BaselineStats;
import io.sentinel.sre.domain.anomaly.DetectionResult;
import jakarta.enterprise.context.ApplicationScoped;

@ApplicationScoped
public class SpikeDetector {

    public DetectionResult detect(double[] detectionSamples, BaselineStats baseline, AnomalyDetectionRule rule) {
        AnomalyConfidence confidence = baseline.confidence(rule.minSampleCount());
        if (confidence == AnomalyConfidence.INCONCLUSIVE || detectionSamples.length == 0) {
            return new DetectionResult(AnomalyType.NO_ANOMALY, null, null, null, AnomalyConfidence.INCONCLUSIVE);
        }

        double mean = baseline.mean();
        double stddev = baseline.stddev();
        double threshold = rule.spikeThreshold();

        double peakValue = detectionSamples[0];
        double maxDeviation = Math.abs(detectionSamples[0] - mean);

        boolean isSpike = false;
        for (double sample : detectionSamples) {
            double deviation = Math.abs(sample - mean);
            if (deviation > maxDeviation) {
                maxDeviation = deviation;
                peakValue = sample;
            }
            if (stddev == 0.0) {
                if (deviation > 0) isSpike = true;
            } else {
                double upper = mean + threshold * stddev;
                double lower = mean - threshold * stddev;
                if (sample > upper || sample < lower) isSpike = true;
            }
        }

        double deviationMagnitude = maxDeviation;
        Double deviationPercent = (mean != 0.0) ? (maxDeviation / Math.abs(mean)) * 100.0 : null;

        if (isSpike) {
            return new DetectionResult(AnomalyType.SPIKE, peakValue, deviationMagnitude, deviationPercent, confidence);
        }
        return new DetectionResult(AnomalyType.NO_ANOMALY, peakValue, deviationMagnitude, deviationPercent, confidence);
    }
}
