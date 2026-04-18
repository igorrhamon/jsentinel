package io.sentinel.sre.domain.sli;

import io.sentinel.sre.domain.model.MetricPoint;
import io.sentinel.sre.domain.model.MetricSnapshot;
import io.sentinel.sre.domain.policy.SliDefinition;
import io.sentinel.sre.domain.policy.SloTarget;
import io.sentinel.sre.domain.policy.WindowSpec;
import io.sentinel.sre.domain.policy.enums.AlertSeverity;
import io.sentinel.sre.domain.policy.enums.EvaluationMethod;
import io.sentinel.sre.domain.policy.enums.MetricUnit;
import io.sentinel.sre.domain.policy.enums.SliType;
import io.sentinel.sre.domain.policy.enums.WindowAlignment;
import io.sentinel.sre.domain.policy.enums.WindowType;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ErrorRateSliEvaluatorTest {

    private final ErrorRateSliEvaluator evaluator = new ErrorRateSliEvaluator();

    @Test
    void shouldCalculateAverageErrorRate() {
        MetricSnapshot snapshot = new MetricSnapshot(
                "prometheus-local",
                Instant.parse("2026-04-18T11:30:00Z"),
                Instant.parse("2026-04-18T12:00:00Z"),
                List.of(
                        new MetricPoint(Instant.parse("2026-04-18T11:40:00Z"), 0.002, Map.of()),
                        new MetricPoint(Instant.parse("2026-04-18T11:50:00Z"), 0.001, Map.of()),
                        new MetricPoint(Instant.parse("2026-04-18T11:55:00Z"), 0.003, Map.of())
                ),
                List.of(),
                null,
                null,
                "snapshot"
        );

        double measured = evaluator.evaluate(definition(), snapshot).orElseThrow();

        assertEquals(0.002, measured, 0.0000001);
    }

    @Test
    void shouldReturnEmptyWhenPointsMissing() {
        MetricSnapshot snapshot = new MetricSnapshot(
                "prometheus-local",
                Instant.parse("2026-04-18T11:30:00Z"),
                Instant.parse("2026-04-18T12:00:00Z"),
                List.of(),
                List.of(),
                null,
                null,
                "snapshot"
        );

        assertTrue(evaluator.evaluate(definition(), snapshot).isEmpty());
    }

    @Test
    void shouldSupportErrorRateRatioOnly() {
        assertTrue(evaluator.supports(definition()));

        SliDefinition wrongType = new SliDefinition(
                "availability",
                SliType.AVAILABILITY,
                EvaluationMethod.RATIO,
                definition().metricSource(),
                definition().slo(),
                List.of(),
                120,
                0.9,
                null
        );

        assertFalse(evaluator.supports(wrongType));
    }

    private SliDefinition definition() {
        return new SliDefinition(
                "error-rate",
                SliType.ERROR_RATE,
                EvaluationMethod.RATIO,
                new io.sentinel.sre.domain.policy.MetricSourceRef(
                        "prometheus-local",
                        "error_rate",
                        MetricUnit.RATIO,
                        60,
                        null
                ),
                new SloTarget(
                        0.005,
                        null,
                        io.sentinel.sre.domain.policy.enums.ComparisonOperator.LESS_THAN,
                        AlertSeverity.CRITICAL,
                        new WindowSpec(WindowType.ROLLING, 1800, WindowAlignment.POLICY_ALIGNED, 120, 0.9)
                ),
                List.of(),
                120,
                0.9,
                null
        );
    }
}
