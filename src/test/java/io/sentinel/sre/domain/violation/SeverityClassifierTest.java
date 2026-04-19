package io.sentinel.sre.domain.violation;

import io.sentinel.sre.application.violation.SeverityClassifier;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;

class SeverityClassifierTest {

    private SeverityClassifier classifier;

    @BeforeEach
    void setUp() {
        classifier = new SeverityClassifier();
    }

    @Test
    void budgetExhausted_returnsCritical() {
        assertEquals(EvidenceSeverity.CRITICAL, classifier.classify(Optional.of(budget(100.0, 6.0))));
    }

    @Test
    void burnRateFiveX_returnsCritical() {
        assertEquals(EvidenceSeverity.CRITICAL, classifier.classify(Optional.of(budget(60.0, 5.0))));
    }

    @Test
    void consumedEightyPercent_returnsCritical() {
        assertEquals(EvidenceSeverity.CRITICAL, classifier.classify(Optional.of(budget(80.0, 1.5))));
    }

    @Test
    void burnRateTwoX_returnsHigh() {
        assertEquals(EvidenceSeverity.HIGH, classifier.classify(Optional.of(budget(40.0, 2.0))));
    }

    @Test
    void consumedFiftyPercent_returnsHigh() {
        assertEquals(EvidenceSeverity.HIGH, classifier.classify(Optional.of(budget(50.0, 1.2))));
    }

    @Test
    void burnRateOneX_returnsMedium() {
        assertEquals(EvidenceSeverity.MEDIUM, classifier.classify(Optional.of(budget(30.0, 1.0))));
    }

    @Test
    void withinBudgetLowBurn_returnsLow() {
        assertEquals(EvidenceSeverity.LOW, classifier.classify(Optional.of(budget(10.0, 0.5))));
    }

    @Test
    void emptyBudget_returnsNone() {
        assertEquals(EvidenceSeverity.NONE, classifier.classify(Optional.empty()));
    }

    private ErrorBudget budget(double consumedPercent, double burnRateMultiplier) {
        double allowed = 36.0;
        double actual = allowed * consumedPercent / 100.0;
        return new ErrorBudget(consumedPercent, burnRateMultiplier * 0.01, burnRateMultiplier, allowed, actual);
    }
}
