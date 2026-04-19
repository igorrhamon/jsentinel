package io.sentinel.sre.application.anomaly;

import org.junit.jupiter.api.Test;

import java.time.Duration;

import static org.junit.jupiter.api.Assertions.*;

class AnomalyDetectionRuleTest {

    private AnomalyDetectionRule rule(Double spike, Double deviation, Double trend) {
        return new AnomalyDetectionRule(
                "r1", "up", "prom",
                Duration.ofHours(24), Duration.ofMinutes(5),
                30, 15.0,
                spike, deviation, null, 3, trend,
                200.0, 100.0, 50.0);
    }

    @Test
    void ruleWithSpikeThreshold_isValid() {
        assertDoesNotThrow(() -> rule(3.0, null, null).validate());
    }

    @Test
    void ruleWithDeviationThreshold_isValid() {
        assertDoesNotThrow(() -> rule(null, 50.0, null).validate());
    }

    @Test
    void ruleWithTrendThreshold_isValid() {
        assertDoesNotThrow(() -> rule(null, null, 0.05).validate());
    }

    @Test
    void ruleWithAllThresholds_isValid() {
        assertDoesNotThrow(() -> rule(3.0, 50.0, 0.05).validate());
    }

    @Test
    void ruleWithNoThresholds_throwsIllegalState() {
        assertThrows(IllegalStateException.class, () -> rule(null, null, null).validate());
    }
}
