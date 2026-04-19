package io.sentinel.sre.application.anomaly;

import io.sentinel.sre.domain.anomaly.AnomalyConfidence;
import io.sentinel.sre.domain.anomaly.AnomalyType;
import io.sentinel.sre.domain.anomaly.BaselineStats;
import io.sentinel.sre.domain.anomaly.DetectionResult;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;

import static org.junit.jupiter.api.Assertions.*;

class DeviationDetectorTest {

    private static final Instant START = Instant.parse("2026-04-18T12:00:00Z");
    private static final Instant END = Instant.parse("2026-04-19T12:00:00Z");
    private final DeviationDetector detector = new DeviationDetector();

    private BaselineStats stats(double mean, int samples) {
        return new BaselineStats(mean, 0.01, samples, 1.0, START, END);
    }

    private AnomalyDetectionRule ruleWith(double deviationPct, Integer minDuration) {
        return new AnomalyDetectionRule(
                "r1", "up", "prom", Duration.ofHours(24), Duration.ofMinutes(5),
                30, 15.0, null, deviationPct, null, minDuration, null, 200, 100, 50);
    }

    private AnomalyDetectionRule ruleWithAbsoluteThreshold(double absThreshold, Integer minDuration) {
        return new AnomalyDetectionRule(
                "r1", "up", "prom", Duration.ofHours(24), Duration.ofMinutes(5),
                30, 15.0, null, 50.0, absThreshold, minDuration, null, 200, 100, 50);
    }

    @Test
    void deviationExceedsThresholdForMinDuration_returnsSustainedDeviation() {
        // baseline_mean=100, detection=[160,162,158,165] → mean≈161, deviation≈61% > 50%
        BaselineStats baseline = stats(100.0, 60);
        double[] detection = {160.0, 162.0, 158.0, 165.0};
        DetectionResult result = detector.detect(detection, baseline, ruleWith(50.0, 3));
        assertEquals(AnomalyType.SUSTAINED_DEVIATION, result.anomalyType());
        assertNotNull(result.deviationPercent());
        assertTrue(result.deviationPercent() > 50.0);
        assertEquals(AnomalyConfidence.FULL, result.confidence());
    }

    @Test
    void deviationExceedsThresholdButBelowMinDuration_returnsNoAnomaly() {
        // Only 2 samples, minDuration=3 → below minimum
        BaselineStats baseline = stats(100.0, 60);
        double[] detection = {160.0, 162.0};
        DetectionResult result = detector.detect(detection, baseline, ruleWith(50.0, 3));
        assertEquals(AnomalyType.NO_ANOMALY, result.anomalyType());
    }

    @Test
    void deviationBelowThreshold_returnsNoAnomaly() {
        // baseline_mean=100, detection=[103,104,105] → mean≈104, deviation≈4% < 50%
        BaselineStats baseline = stats(100.0, 60);
        double[] detection = {103.0, 104.0, 105.0};
        DetectionResult result = detector.detect(detection, baseline, ruleWith(50.0, 3));
        assertEquals(AnomalyType.NO_ANOMALY, result.anomalyType());
    }

    @Test
    void zeroBaselineMean_usesAbsoluteThreshold_exceedsThreshold() {
        BaselineStats baseline = stats(0.0, 60);
        double[] detection = {0.6, 0.7, 0.8};
        AnomalyDetectionRule rule = ruleWithAbsoluteThreshold(0.5, 3);
        DetectionResult result = detector.detect(detection, baseline, rule);
        assertEquals(AnomalyType.SUSTAINED_DEVIATION, result.anomalyType());
    }

    @Test
    void zeroBaselineMean_noAbsoluteThreshold_returnsInconclusive() {
        // baseline_mean==0, no absolute threshold → INCONCLUSIVE
        BaselineStats baseline = stats(0.0, 60);
        double[] detection = {0.6, 0.7, 0.8};
        AnomalyDetectionRule rule = new AnomalyDetectionRule(
                "r1", "up", "prom", Duration.ofHours(24), Duration.ofMinutes(5),
                30, 15.0, null, 50.0, null, 3, null, 200, 100, 50);
        DetectionResult result = detector.detect(detection, baseline, rule);
        assertEquals(AnomalyConfidence.INCONCLUSIVE, result.confidence());
    }

    @Test
    void insufficientBaselineSamples_returnsInconclusive() {
        BaselineStats baseline = stats(100.0, 5); // 5 < 30 minSampleCount
        double[] detection = {160.0, 162.0, 158.0};
        DetectionResult result = detector.detect(detection, baseline, ruleWith(50.0, 3));
        assertEquals(AnomalyConfidence.INCONCLUSIVE, result.confidence());
        assertEquals(AnomalyType.NO_ANOMALY, result.anomalyType());
    }

    @Test
    void falsePositve_noisySignal_individualExceedsButMeanDoesNot() {
        // Individual samples straddle the threshold but mean stays below 50%
        // baseline=100, detection=[149, 51, 149, 51, 149, 51] → mean=100, deviation=0%
        BaselineStats baseline = stats(100.0, 60);
        double[] detection = {149.0, 51.0, 149.0, 51.0, 149.0, 51.0};
        DetectionResult result = detector.detect(detection, baseline, ruleWith(50.0, 3));
        assertEquals(AnomalyType.NO_ANOMALY, result.anomalyType(),
                "Noisy signal with mean on baseline must not trigger sustained deviation");
    }
}
