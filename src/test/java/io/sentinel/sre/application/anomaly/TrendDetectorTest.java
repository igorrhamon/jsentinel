package io.sentinel.sre.application.anomaly;

import io.sentinel.sre.domain.anomaly.AnomalyConfidence;
import io.sentinel.sre.domain.anomaly.AnomalyType;
import io.sentinel.sre.domain.anomaly.BaselineStats;
import io.sentinel.sre.domain.anomaly.DetectionResult;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;

import static org.junit.jupiter.api.Assertions.*;

class TrendDetectorTest {

    private static final Instant START = Instant.parse("2026-04-18T12:00:00Z");
    private static final Instant END = Instant.parse("2026-04-19T12:00:00Z");
    private final TrendDetector detector = new TrendDetector();

    private BaselineStats stats60() {
        return new BaselineStats(1.0, 0.1, 60, 1.0, START, END);
    }

    private AnomalyDetectionRule ruleWith(double slopeThreshold, int minRun) {
        return new AnomalyDetectionRule(
                "r1", "up", "prom", Duration.ofHours(24), Duration.ofMinutes(5),
                30, 15.0, null, null, null, minRun, slopeThreshold, 200, 100, 50);
    }

    @Test
    void sustainedSlopeAboveThreshold_returnsTrendChange() {
        // samples rise by 1.0 per 15s → slope = 1/15 ≈ 0.0667 per second > threshold 0.05
        double[] samples = {1.0, 2.0, 3.0, 4.0, 5.0};
        DetectionResult result = detector.detect(samples, stats60(), ruleWith(0.05, 3));
        assertEquals(AnomalyType.TREND_CHANGE, result.anomalyType());
        assertEquals(AnomalyConfidence.FULL, result.confidence());
        assertNotNull(result.observedValue());
    }

    @Test
    void slopeAboveThresholdButNotConsecutive_returnsNoAnomaly() {
        // Pattern: rise-plateau-fall-plateau-rise-plateau-fall
        // slopes alternate: high (rise/15), low (plateau/15), high (fall/15), low, ...
        // Only the "low" slopes are below threshold, breaking every run at 2
        // samples: 0, 1.0, 1.05, 0, 1.0, 1.05, 0  scrapeInterval=15
        // slope[0]=(1.0-0.0)/15=0.067>0.05, slope[1]=(1.05-1.0)/15=0.0033<0.05 (reset)
        // slope[2]=(0.0-1.05)/15=abs=0.07>0.05, slope[3]=(1.0-0.0)/15=0.067>0.05
        // slope[4]=(1.05-1.0)/15=0.0033<0.05 (reset), slope[5]=abs=0.07>0.05
        // maxRun=2 < 3=minRun → NO_ANOMALY
        double[] samples = {0.0, 1.0, 1.05, 0.0, 1.0, 1.05, 0.0};
        DetectionResult result = detector.detect(samples, stats60(), ruleWith(0.05, 3));
        assertEquals(AnomalyType.NO_ANOMALY, result.anomalyType());
    }

    @Test
    void slopeBelowThreshold_returnsNoAnomaly() {
        // samples rise by 0.01 per 15s → slope ≈ 0.00067 < threshold 0.05
        double[] samples = {1.0, 1.01, 1.02, 1.03, 1.04};
        DetectionResult result = detector.detect(samples, stats60(), ruleWith(0.05, 3));
        assertEquals(AnomalyType.NO_ANOMALY, result.anomalyType());
    }

    @Test
    void negativeSlopeDecreasingTrend_returnsTrendChange() {
        // samples fall sharply: slope = -2/15 ≈ -0.133 per second, abs > 0.05
        double[] samples = {10.0, 8.0, 6.0, 4.0, 2.0};
        DetectionResult result = detector.detect(samples, stats60(), ruleWith(0.05, 3));
        assertEquals(AnomalyType.TREND_CHANGE, result.anomalyType());
    }

    @Test
    void constantSignal_slopeZero_returnsNoAnomaly() {
        double[] samples = {5.0, 5.0, 5.0, 5.0, 5.0};
        DetectionResult result = detector.detect(samples, stats60(), ruleWith(0.05, 3));
        assertEquals(AnomalyType.NO_ANOMALY, result.anomalyType());
    }

    @Test
    void singleSample_insufficientForSlope_returnsInconclusive() {
        double[] samples = {5.0};
        DetectionResult result = detector.detect(samples, stats60(), ruleWith(0.05, 3));
        assertEquals(AnomalyConfidence.INCONCLUSIVE, result.confidence());
    }

    @Test
    void falsePositive_gradualNoisySignal_runBelowMinDuration_returnsNoAnomaly() {
        // Noisy signal where slope briefly exceeds threshold but never for minRun=5 consecutive
        // Pattern: gradual rise (slope>threshold), then flat (slope<threshold), repeat
        // slopes: 0.08, 0.001, 0.08, 0.001, 0.08, 0.001 → max consecutive = 1 < 5
        // samples constructed so diffs follow that pattern with scrapeInterval=15
        // diff=1.2 → slope=1.2/15=0.08>0.05; diff=0.015 → slope=0.015/15=0.001<0.05
        double[] samples = {0.0, 1.2, 1.215, 2.415, 2.43, 3.63, 3.645};
        DetectionResult result = detector.detect(samples, stats60(), ruleWith(0.05, 5));
        assertEquals(AnomalyType.NO_ANOMALY, result.anomalyType(),
                "Intermittent slope spikes must not trigger TREND_CHANGE when run < minDurationSamples");
    }
}
