package io.sentinel.sre.domain.sli;

import io.sentinel.sre.domain.model.HistogramBucket;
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

class LatencySliEvaluatorTest {

    private final LatencySliEvaluator evaluator = new LatencySliEvaluator(new HistogramQuantileInterpolator());

    @Test
    void shouldEvaluateLatencyUsingHistogramPercentile() {
        MetricSnapshot snapshot = new MetricSnapshot(
                "prometheus-local",
                Instant.parse("2026-04-18T11:30:00Z"),
                Instant.parse("2026-04-18T12:00:00Z"),
                List.of(),
                List.of(
                        new HistogramBucket(100.0, 80),
                        new HistogramBucket(200.0, 95),
                        new HistogramBucket(400.0, 100)
                ),
                null,
                null,
                "snapshot"
        );

        double value = evaluator.evaluate(histogramDefinition(), snapshot).orElseThrow();

        assertEquals(200.0, value, 0.000001);
    }

    @Test
    void shouldEvaluateLatencyUsingLatestPrecomputedQuantilePoint() {
        MetricSnapshot snapshot = new MetricSnapshot(
                "prometheus-local",
                Instant.parse("2026-04-18T11:30:00Z"),
                Instant.parse("2026-04-18T12:00:00Z"),
                List.of(
                        new MetricPoint(Instant.parse("2026-04-18T11:55:00Z"), 0.210, Map.of()),
                        new MetricPoint(Instant.parse("2026-04-18T11:59:00Z"), 0.240, Map.of())
                ),
                List.of(),
                null,
                null,
                "snapshot"
        );

        double value = evaluator.evaluate(precomputedDefinition(), snapshot).orElseThrow();

        assertEquals(0.240, value, 0.000001);
    }

    private SliDefinition histogramDefinition() {
        return new SliDefinition(
                "latency-p95",
                SliType.LATENCY,
                EvaluationMethod.HISTOGRAM,
                new io.sentinel.sre.domain.policy.MetricSourceRef(
                        "prometheus-local",
                        "latency_bucket",
                        MetricUnit.MILLISECONDS,
                        60,
                        null
                ),
                new SloTarget(
                        250.0,
                        95,
                        io.sentinel.sre.domain.policy.enums.ComparisonOperator.LESS_THAN_OR_EQUAL,
                        AlertSeverity.WARNING,
                        new WindowSpec(WindowType.ROLLING, 1800, WindowAlignment.POLICY_ALIGNED, 120, 0.9)
                ),
                List.of(),
                120,
                0.9,
                null
        );
    }

    private SliDefinition precomputedDefinition() {
        return new SliDefinition(
                "latency-p95-precomputed",
                SliType.LATENCY,
                EvaluationMethod.PRECOMPUTED_QUANTILE,
                new io.sentinel.sre.domain.policy.MetricSourceRef(
                        "prometheus-local",
                        "latency_quantile",
                        MetricUnit.SECONDS,
                        60,
                        null
                ),
                new SloTarget(
                        300.0,
                        95,
                        io.sentinel.sre.domain.policy.enums.ComparisonOperator.LESS_THAN_OR_EQUAL,
                        AlertSeverity.WARNING,
                        new WindowSpec(WindowType.ROLLING, 1800, WindowAlignment.POLICY_ALIGNED, 120, 0.9)
                ),
                List.of(),
                120,
                0.9,
                null
        );
    }
}
