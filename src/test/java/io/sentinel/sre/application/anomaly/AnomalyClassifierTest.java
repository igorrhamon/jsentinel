package io.sentinel.sre.application.anomaly;

import io.sentinel.sre.domain.anomaly.AnomalyConfidence;
import io.sentinel.sre.domain.anomaly.AnomalySeverity;
import io.sentinel.sre.domain.anomaly.AnomalyType;
import io.sentinel.sre.domain.anomaly.DetectionResult;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class AnomalyClassifierTest {

    private AnomalyDetectionRule rule() {
        return new AnomalyDetectionRule(
                "r1", "up", "prom", Duration.ofHours(24), Duration.ofMinutes(5),
                30, 15.0, 3.0, 50.0, null, 3, 0.05, 200.0, 100.0, 50.0);
    }

    private DetectionResult spike(double deviationPct) {
        return new DetectionResult(AnomalyType.SPIKE, 0.5, 0.4, deviationPct, AnomalyConfidence.FULL);
    }

    private DetectionResult deviation(double deviationPct) {
        return new DetectionResult(AnomalyType.SUSTAINED_DEVIATION, 150.0, 50.0, deviationPct, AnomalyConfidence.FULL);
    }

    private DetectionResult noAnomaly() {
        return new DetectionResult(AnomalyType.NO_ANOMALY, 1.0, 0.01, 1.0, AnomalyConfidence.FULL);
    }

    private DetectionResult inconclusive() {
        return new DetectionResult(AnomalyType.NO_ANOMALY, null, null, null, AnomalyConfidence.INCONCLUSIVE);
    }

    private final AnomalyClassifier classifier = new AnomalyClassifier();

    @Test
    void singleDetectorFires_primaryTypeSet_noContributing() {
        List<DetectionResult> results = List.of(spike(120.0), noAnomaly(), noAnomaly());
        AnomalyClassifier.Classification c = classifier.classify(results, rule());
        assertEquals(AnomalyType.SPIKE, c.primary());
        assertTrue(c.contributing().isEmpty());
        assertEquals(AnomalySeverity.HIGH, c.severity()); // 120% → HIGH (≥100%)
        assertEquals(AnomalyConfidence.FULL, c.confidence());
    }

    @Test
    void twoDetectorsFire_higherSeverityIsPrimary_lowerGoesToContributing() {
        // spike at 210% → CRITICAL; deviation at 80% → MEDIUM
        List<DetectionResult> results = List.of(spike(210.0), deviation(80.0), noAnomaly());
        AnomalyClassifier.Classification c = classifier.classify(results, rule());
        assertEquals(AnomalyType.SPIKE, c.primary());
        assertEquals(1, c.contributing().size());
        assertEquals(AnomalyType.SUSTAINED_DEVIATION, c.contributing().get(0));
        assertEquals(AnomalySeverity.CRITICAL, c.severity());
    }

    @Test
    void allNoAnomaly_returnsNoAnomaly() {
        List<DetectionResult> results = List.of(noAnomaly(), noAnomaly(), noAnomaly());
        AnomalyClassifier.Classification c = classifier.classify(results, rule());
        assertEquals(AnomalyType.NO_ANOMALY, c.primary());
        assertTrue(c.contributing().isEmpty());
        assertEquals(AnomalySeverity.NONE, c.severity());
    }

    @Test
    void allInconclusive_returnsNoAnomalyWithInconclusive() {
        List<DetectionResult> results = List.of(inconclusive(), inconclusive());
        AnomalyClassifier.Classification c = classifier.classify(results, rule());
        assertEquals(AnomalyType.NO_ANOMALY, c.primary());
        assertEquals(AnomalyConfidence.INCONCLUSIVE, c.confidence());
        assertEquals(AnomalySeverity.NONE, c.severity());
    }

    @Test
    void deviationPercent_mediumThreshold_mediumSeverity() {
        // 60% deviation → MEDIUM (≥50%, <100%)
        List<DetectionResult> results = List.of(deviation(60.0), noAnomaly());
        AnomalyClassifier.Classification c = classifier.classify(results, rule());
        assertEquals(AnomalySeverity.MEDIUM, c.severity());
    }

    @Test
    void deviationPercent_belowAllThresholds_lowSeverity() {
        // anomaly detected but deviation 30% < 50% medium threshold → LOW
        List<DetectionResult> results = List.of(spike(30.0), noAnomaly());
        AnomalyClassifier.Classification c = classifier.classify(results, rule());
        assertEquals(AnomalySeverity.LOW, c.severity());
        assertEquals(AnomalyType.SPIKE, c.primary());
    }
}
