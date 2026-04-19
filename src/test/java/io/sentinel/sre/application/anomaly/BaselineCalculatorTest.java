package io.sentinel.sre.application.anomaly;

import io.sentinel.sre.domain.anomaly.AnomalyConfidence;
import io.sentinel.sre.domain.anomaly.BaselineStats;
import io.sentinel.sre.domain.model.MetricPoint;
import io.sentinel.sre.domain.model.MetricSnapshot;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

class BaselineCalculatorTest {

    private static final Instant NOW = Instant.parse("2026-04-19T12:00:00Z");

    private AnomalyDetectionRule ruleWith(int minSamples, double scrapeInterval) {
        return new AnomalyDetectionRule(
                "test-rule", "up", "prom", Duration.ofHours(24), Duration.ofMinutes(5),
                minSamples, scrapeInterval, 3.0, null, null, null, null, 200, 100, 50);
    }

    private MetricSnapshot snapshotOf(Instant start, Instant end, double... values) {
        List<MetricPoint> points = new ArrayList<>();
        long step = 15;
        long ts = start.getEpochSecond();
        for (double v : values) {
            points.add(new MetricPoint(Instant.ofEpochSecond(ts), v, Map.of()));
            ts += step;
        }
        return new MetricSnapshot("prom", start, end, points, List.of(), null, null, "hash");
    }

    @Test
    void correctMeanAndPopulationStddev() {
        // values: 1, 2, 3 → mean=2, variance=(1+0+1)/3=0.667, stddev≈0.8165
        double[] vals = {1.0, 2.0, 3.0};
        BaselineCalculator calc = new BaselineCalculator(
                (src, s, e) -> snapshotOf(s, e, vals));
        AnomalyDetectionRule rule = ruleWith(1, 15);
        BaselineStats stats = calc.computeOrGet(rule, NOW);
        assertEquals(2.0, stats.mean(), 1e-10);
        assertEquals(Math.sqrt(2.0 / 3.0), stats.stddev(), 1e-10);
        assertEquals(3, stats.sampleCount());
    }

    @Test
    void constantBaseline_stddevIsZero() {
        double[] vals = {5.0, 5.0, 5.0, 5.0};
        BaselineCalculator calc = new BaselineCalculator(
                (src, s, e) -> snapshotOf(s, e, vals));
        BaselineStats stats = calc.computeOrGet(ruleWith(1, 15), NOW);
        assertEquals(5.0, stats.mean(), 1e-10);
        assertEquals(0.0, stats.stddev(), 1e-10);
    }

    @Test
    void singleSample_stddevIsZero() {
        BaselineCalculator calc = new BaselineCalculator(
                (src, s, e) -> snapshotOf(s, e, 7.0));
        BaselineStats stats = calc.computeOrGet(ruleWith(1, 15), NOW);
        assertEquals(7.0, stats.mean(), 1e-10);
        assertEquals(0.0, stats.stddev(), 1e-10);
        assertEquals(1, stats.sampleCount());
    }

    @Test
    void cacheHit_doesNotReFetch() {
        AtomicInteger fetchCount = new AtomicInteger(0);
        double[] vals = {1.0, 2.0, 3.0};
        BaselineCalculator calc = new BaselineCalculator((src, s, e) -> {
            fetchCount.incrementAndGet();
            return snapshotOf(s, e, vals);
        });
        AnomalyDetectionRule rule = ruleWith(1, 15);
        calc.computeOrGet(rule, NOW);
        calc.computeOrGet(rule, NOW);
        assertEquals(1, fetchCount.get(), "Baseline should be fetched only once for same window");
    }

    @Test
    void insufficientSamples_isSufficientReturnsFalse() {
        double[] vals = {1.0, 2.0}; // only 2 samples
        BaselineCalculator calc = new BaselineCalculator(
                (src, s, e) -> snapshotOf(s, e, vals));
        BaselineStats stats = calc.computeOrGet(ruleWith(30, 15), NOW);
        assertFalse(stats.isSufficient(30));
        assertEquals(AnomalyConfidence.INCONCLUSIVE, stats.confidence(30));
    }

    @Test
    void emptyBaseline_returnsZeroStats() {
        BaselineCalculator calc = new BaselineCalculator(
                (src, s, e) -> new MetricSnapshot("prom", s, e, List.of(), List.of(), null, null, "empty"));
        BaselineStats stats = calc.computeOrGet(ruleWith(30, 15), NOW);
        assertEquals(0, stats.sampleCount());
        assertEquals(0.0, stats.mean(), 1e-10);
        assertFalse(stats.isSufficient(1));
    }
}
