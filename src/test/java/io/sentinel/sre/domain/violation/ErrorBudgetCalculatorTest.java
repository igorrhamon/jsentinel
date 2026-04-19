package io.sentinel.sre.domain.violation;

import io.sentinel.sre.application.violation.ErrorBudgetCalculator;
import io.sentinel.sre.domain.evaluation.EvaluationResult;
import io.sentinel.sre.domain.evaluation.EvaluationStatus;
import io.sentinel.sre.domain.policy.enums.SliType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class ErrorBudgetCalculatorTest {

    private static final double DELTA = 0.01;
    private static final Instant NOW = Instant.parse("2026-04-19T12:00:00Z");
    private static final Instant WINDOW_START = NOW.minus(Duration.ofHours(1));

    private ErrorBudgetCalculator calculator;

    @BeforeEach
    void setUp() {
        calculator = new ErrorBudgetCalculator();
    }

    @Test
    void availability_computesConsumedPercent() {
        // allowed = (1-0.99)*3600 = 36s; actual = (1-0.97)*3600 = 108s; consumed = 300%
        Optional<ErrorBudget> budget = calculator.calculate(availabilityResult(0.97, 0.99), Duration.ofHours(1));

        assertTrue(budget.isPresent());
        assertEquals(300.0, budget.get().consumedPercent(), DELTA);
        assertEquals(36.0, budget.get().allowedErrorSeconds(), DELTA);
        assertEquals(108.0, budget.get().actualErrorSeconds(), DELTA);
    }

    @Test
    void availability_withinBudget_returnsLowConsumed() {
        // allowed = 36s; actual = 0.005*3600 = 18s → 50%
        Optional<ErrorBudget> budget = calculator.calculate(availabilityResult(0.995, 0.99), Duration.ofHours(1));

        assertTrue(budget.isPresent());
        assertEquals(50.0, budget.get().consumedPercent(), DELTA);
    }

    @Test
    void errorRate_computesConsumedPercent() {
        // measured/target = 0.02/0.01 = 200%
        Optional<ErrorBudget> budget = calculator.calculate(errorRateResult(0.02, 0.01), Duration.ofHours(1));

        assertTrue(budget.isPresent());
        assertEquals(200.0, budget.get().consumedPercent(), DELTA);
    }

    @Test
    void zeroAllowedError_isExhausted() {
        // target = 1.0 → allowed = 0s, any actual error → exhausted
        Optional<ErrorBudget> budget = calculator.calculate(availabilityResult(0.99, 1.0), Duration.ofHours(1));

        assertTrue(budget.isPresent());
        assertTrue(budget.get().isExhausted());
    }

    @Test
    void nullMeasuredValue_returnsEmpty() {
        EvaluationResult result = new EvaluationResult(
                "pol1", "1.0.0", "sli1", SliType.AVAILABILITY,
                NOW, WINDOW_START, NOW, WINDOW_START, NOW,
                null, 0.99, EvaluationStatus.UNKNOWN, "hash", List.of(), null);

        assertTrue(calculator.calculate(result, Duration.ofHours(1)).isEmpty());
    }

    @Test
    void idempotency_sameInputProducesBitIdenticalOutput() {
        EvaluationResult result = availabilityResult(0.97, 0.99);
        Duration window = Duration.ofHours(1);

        Optional<ErrorBudget> first = calculator.calculate(result, window);
        Optional<ErrorBudget> second = calculator.calculate(result, window);

        assertTrue(first.isPresent() && second.isPresent());
        assertEquals(first.get().consumedPercent(), second.get().consumedPercent());
        assertEquals(first.get().burnRateMultiplier(), second.get().burnRateMultiplier());
        assertEquals(first.get().burnRate(), second.get().burnRate());
    }

    private EvaluationResult availabilityResult(double measured, double target) {
        return new EvaluationResult(
                "pol1", "1.0.0", "sli1", SliType.AVAILABILITY,
                NOW, WINDOW_START, NOW, WINDOW_START, NOW,
                measured, target, EvaluationStatus.DEGRADED, "hash", List.of(), null);
    }

    private EvaluationResult errorRateResult(double measured, double target) {
        return new EvaluationResult(
                "pol1", "1.0.0", "sli1", SliType.ERROR_RATE,
                NOW, WINDOW_START, NOW, WINDOW_START, NOW,
                measured, target, EvaluationStatus.DEGRADED, "hash", List.of(), null);
    }
}
