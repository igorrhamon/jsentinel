package io.sentinel.sre.application.anomaly;

import io.sentinel.sre.domain.anomaly.AnomalyConfidence;
import io.sentinel.sre.domain.anomaly.AnomalyType;
import io.sentinel.sre.domain.anomaly.BaselineStats;
import io.sentinel.sre.domain.anomaly.DetectionResult;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;

import static org.junit.jupiter.api.Assertions.*;

class SpikeDetectorTest {

    private static final Instant START = Instant.parse("2026-04-18T12:00:00Z");
    private static final Instant END = Instant.parse("2026-04-19T12:00:00Z");

    private BaselineStats stats(double mean, double stddev, int samples, double coverage) {
        return new BaselineStats(mean, stddev, samples, coverage, START, END);
    }

    private AnomalyDetectionRule ruleWithThreshold(double threshold) {
        return new AnomalyDetectionRule(
                "r1", "up", "prom", Duration.ofHours(24), Duration.ofMinutes(5),
                30, 15.0, threshold, null, null, null, null, 200, 100, 50);
    }

    private final SpikeDetector detector = new SpikeDetector();

    @Test
    void spikeAboveUpperBound_returnsSpike() {
        // mean=0.10, stddev=0.02, threshold=3.0 → upper=0.16, sample=0.22 → SPIKE
        BaselineStats baseline = stats(0.10, 0.02, 60, 1.0);
        DetectionResult result = detector.detect(new double[]{0.22}, baseline, ruleWithThreshold(3.0));
        assertEquals(AnomalyType.SPIKE, result.anomalyType());
        assertEquals(AnomalyConfidence.FULL, result.confidence());
        assertEquals(0.22, result.observedValue(), 1e-10);
        assertTrue(result.deviationMagnitude() > 0);
    }

    @Test
    void spikeBelowLowerBound_returnsSpike() {
        // mean=0.10, stddev=0.02, threshold=3.0 → lower=0.04, sample=0.01 → SPIKE
        BaselineStats baseline = stats(0.10, 0.02, 60, 1.0);
        DetectionResult result = detector.detect(new double[]{0.01}, baseline, ruleWithThreshold(3.0));
        assertEquals(AnomalyType.SPIKE, result.anomalyType());
    }

    @Test
    void withinBounds_returnsNoAnomaly() {
        // mean=0.10, stddev=0.02, threshold=3.0 → bounds=[0.04, 0.16], sample=0.12 → no spike
        BaselineStats baseline = stats(0.10, 0.02, 60, 1.0);
        DetectionResult result = detector.detect(new double[]{0.12}, baseline, ruleWithThreshold(3.0));
        assertEquals(AnomalyType.NO_ANOMALY, result.anomalyType());
    }

    @Test
    void constantBaseline_anyDeviation_returnsSpike() {
        // stddev=0, any deviation from mean triggers SPIKE
        BaselineStats baseline = stats(5.0, 0.0, 60, 1.0);
        DetectionResult result = detector.detect(new double[]{5.0001}, baseline, ruleWithThreshold(3.0));
        assertEquals(AnomalyType.SPIKE, result.anomalyType());
    }

    @Test
    void constantBaseline_noDeviation_returnsNoAnomaly() {
        BaselineStats baseline = stats(5.0, 0.0, 60, 1.0);
        DetectionResult result = detector.detect(new double[]{5.0}, baseline, ruleWithThreshold(3.0));
        assertEquals(AnomalyType.NO_ANOMALY, result.anomalyType());
    }

    @Test
    void insufficientBaseline_returnsInconclusive() {
        BaselineStats baseline = stats(0.10, 0.02, 5, 0.10);
        AnomalyDetectionRule rule = ruleWithThreshold(3.0);
        DetectionResult result = detector.detect(new double[]{0.99}, baseline, rule);
        assertEquals(AnomalyConfidence.INCONCLUSIVE, result.confidence());
        assertEquals(AnomalyType.NO_ANOMALY, result.anomalyType());
    }

    @Test
    void idempotency_sameInputTwice_identicalResult() {
        BaselineStats baseline = stats(0.10, 0.02, 60, 1.0);
        AnomalyDetectionRule rule = ruleWithThreshold(3.0);
        double[] samples = {0.22};
        DetectionResult r1 = detector.detect(samples, baseline, rule);
        DetectionResult r2 = detector.detect(samples, baseline, rule);
        assertEquals(r1, r2);
    }

    @Test
    void idempotency_noAnomaly_sameInputTwice_identicalResult() {
        BaselineStats baseline = stats(0.10, 0.02, 60, 1.0);
        AnomalyDetectionRule rule = ruleWithThreshold(3.0);
        double[] samples = {0.11};
        DetectionResult r1 = detector.detect(samples, baseline, rule);
        DetectionResult r2 = detector.detect(samples, baseline, rule);
        assertEquals(r1, r2);
    }
}
