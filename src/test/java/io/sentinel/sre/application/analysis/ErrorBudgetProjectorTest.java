package io.sentinel.sre.application.analysis;

import io.sentinel.sre.domain.policy.enums.SliType;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ErrorBudgetProjectorTest {

    @Test
    void zero_breaches_produces_zero_budget() {
        // All error rates = 0.001, threshold = 0.01 (no breach)
        double[] values = new double[100];
        for (int i = 0; i < 100; i++) values[i] = 0.001;
        var proj = ErrorBudgetProjector.project(values, 0.01, SliType.ERROR_RATE, 60, 60, 0.99);
        assertEquals(0.0, proj.basisBreachFraction());
        assertNotNull(proj.projectedMonthlyBudgetConsumedPercent());
        assertEquals(0.0, proj.projectedMonthlyBudgetConsumedPercent(), 1e-10);
    }

    @Test
    void all_breach_returns_100_pct() {
        // All availability values = 0.99, threshold = 0.999 → all breach
        double[] values = new double[100];
        for (int i = 0; i < 100; i++) values[i] = 0.99;
        var proj = ErrorBudgetProjector.project(values, 0.999, SliType.AVAILABILITY, 60, 60, 0.999);
        assertEquals(1.0, proj.basisBreachFraction(), 1e-10);
        // allowed breach = (1-0.999)*monthly = 0.001*2592000 = 2592s
        // projected breach = 1.0 * 2592000 → 100000% consumed
        assertTrue(proj.projectedMonthlyBudgetConsumedPercent() > 100.0);
    }

    @Test
    void latency_returns_null_budget_when_slo_nominal_null() {
        double[] values = {100, 200, 150, 130, 180};
        var proj = ErrorBudgetProjector.project(values, 175, SliType.LATENCY, 60, 60, null);
        assertNull(proj.projectedMonthlyBudgetConsumedPercent());
        assertTrue(proj.projectedBreachesPerDay() >= 0);
    }

    @Test
    void empty_array_returns_zero() {
        var proj = ErrorBudgetProjector.project(new double[0], 0.01, SliType.ERROR_RATE, 60, 60, 0.99);
        assertEquals(0.0, proj.projectedBreachesPerDay());
    }

    @Test
    void idempotent_same_inputs_same_output() {
        double[] values = {0.005, 0.012, 0.003, 0.015, 0.008};
        var p1 = ErrorBudgetProjector.project(values, 0.01, SliType.ERROR_RATE, 60, 60, 0.99);
        var p2 = ErrorBudgetProjector.project(values, 0.01, SliType.ERROR_RATE, 60, 60, 0.99);
        assertEquals(p1.basisBreachFraction(), p2.basisBreachFraction());
        assertEquals(p1.projectedMonthlyBudgetConsumedPercent(), p2.projectedMonthlyBudgetConsumedPercent());
    }
}
