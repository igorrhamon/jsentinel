package io.sentinel.sre.integration;

import io.quarkus.test.junit.QuarkusTest;
import io.sentinel.sre.application.engine.EvaluationEngine;
import io.sentinel.sre.application.engine.TraceabilityHashService;
import io.sentinel.sre.application.executor.CoverageValidator;
import io.sentinel.sre.application.executor.MetricsProvider;
import io.sentinel.sre.application.executor.PolicyExecutor;
import io.sentinel.sre.application.executor.SliEvaluatorRegistry;
import io.sentinel.sre.application.executor.StalenessValidator;
import io.sentinel.sre.application.executor.WindowAlignmentResolver;
import io.sentinel.sre.application.window.WindowManager;
import io.sentinel.sre.domain.evaluation.EvaluationResult;
import io.sentinel.sre.domain.model.HistogramBucket;
import io.sentinel.sre.domain.model.MetricPoint;
import io.sentinel.sre.domain.model.MetricSnapshot;
import io.sentinel.sre.domain.policy.AggregationConfig;
import io.sentinel.sre.domain.policy.MetricSourceRef;
import io.sentinel.sre.domain.policy.MonitoredServiceConfig;
import io.sentinel.sre.domain.policy.Policy;
import io.sentinel.sre.domain.policy.SliDefinition;
import io.sentinel.sre.domain.policy.SloTarget;
import io.sentinel.sre.domain.policy.WindowSpec;
import io.sentinel.sre.domain.policy.enums.AggregationStrategy;
import io.sentinel.sre.domain.policy.enums.AlertSeverity;
import io.sentinel.sre.domain.policy.enums.ComparisonOperator;
import io.sentinel.sre.domain.policy.enums.EvaluationMethod;
import io.sentinel.sre.domain.policy.enums.MetricUnit;
import io.sentinel.sre.domain.policy.enums.SliType;
import io.sentinel.sre.domain.policy.enums.WindowAlignment;
import io.sentinel.sre.domain.policy.enums.WindowType;
import io.sentinel.sre.domain.sli.AvailabilitySliEvaluator;
import io.sentinel.sre.domain.sli.ErrorRateSliEvaluator;
import io.sentinel.sre.domain.sli.HistogramQuantileInterpolator;
import io.sentinel.sre.domain.sli.LatencySliEvaluator;
import io.sentinel.sre.infrastructure.metrics.MetricDescriptorValidator;
import io.sentinel.sre.infrastructure.metrics.MetricsFetchCoordinator;
import io.sentinel.sre.infrastructure.metrics.MetricNormalizer;
import jakarta.inject.Inject;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;

@QuarkusTest
class MultiSliEvaluationIT {

    @Inject
    TraceabilityHashService traceabilityHashService;

    @Test
    void shouldEvaluateAllSlisWithSharedReferenceTimestamp() {
        Instant reference = Instant.parse("2026-04-18T12:00:00Z");

        MetricsProvider provider = (source, start, end) -> {
            if (source.query().contains("availability")) {
                return new MetricSnapshot(
                        source.sourceId(),
                        start,
                        end,
                        List.of(
                                new MetricPoint(start.plusSeconds(600), 0.9998, Map.of("service", "checkout-api")),
                                new MetricPoint(start.plusSeconds(1200), 0.9990, Map.of("service", "checkout-api"))
                        ),
                        List.of(),
                        null,
                        null,
                        "availability"
                );
            }
            if (source.query().contains("error_rate")) {
                return new MetricSnapshot(
                        source.sourceId(),
                        start,
                        end,
                        List.of(
                                new MetricPoint(start.plusSeconds(600), 0.0012, Map.of("service", "checkout-api")),
                                new MetricPoint(start.plusSeconds(1200), 0.0009, Map.of("service", "checkout-api"))
                        ),
                        List.of(),
                        null,
                        null,
                        "error-rate"
                );
            }
            return new MetricSnapshot(
                    source.sourceId(),
                    start,
                    end,
                    List.of(),
                    List.of(
                            new HistogramBucket(100.0, 80),
                            new HistogramBucket(200.0, 95),
                            new HistogramBucket(400.0, 100)
                    ),
                    null,
                    null,
                    "latency"
            );
        };

        AvailabilitySliEvaluator availabilityEvaluator = new AvailabilitySliEvaluator();
        ErrorRateSliEvaluator errorRateEvaluator = new ErrorRateSliEvaluator();
        LatencySliEvaluator latencyEvaluator = new LatencySliEvaluator(new HistogramQuantileInterpolator());

        PolicyExecutor executor = new PolicyExecutor(
                new WindowManager(),
                provider,
                traceabilityHashService,
                availabilityEvaluator,
                new SliEvaluatorRegistry(List.of(availabilityEvaluator, errorRateEvaluator, latencyEvaluator)),
                new MetricNormalizer(),
                new MetricDescriptorValidator(),
                new CoverageValidator(),
                new StalenessValidator(),
                new WindowAlignmentResolver(),
                new MetricsFetchCoordinator(provider)
        );
        EvaluationEngine engine = new EvaluationEngine(executor);

        List<EvaluationResult> results = engine.evaluatePolicy(policy(), reference);

        assertEquals(3, results.size());
        Set<Instant> referenceTicks = results.stream().map(EvaluationResult::referenceTimestamp).collect(java.util.stream.Collectors.toSet());
        assertEquals(Set.of(reference), referenceTicks);
    }

    private Policy policy() {
        WindowSpec window = new WindowSpec(WindowType.ROLLING, 1800, WindowAlignment.POLICY_ALIGNED, 120, 0.90);

        SliDefinition availability = new SliDefinition(
                "availability",
                SliType.AVAILABILITY,
                EvaluationMethod.RATIO,
                new MetricSourceRef("prometheus-local", "availability", MetricUnit.RATIO, 60, null),
                new SloTarget(0.999, null, ComparisonOperator.GREATER_THAN_OR_EQUAL, AlertSeverity.CRITICAL, window),
                List.of(),
                120,
                0.90,
                null
        );

        SliDefinition errorRate = new SliDefinition(
                "error-rate",
                SliType.ERROR_RATE,
                EvaluationMethod.RATIO,
                new MetricSourceRef("prometheus-local", "error_rate", MetricUnit.RATIO, 60, null),
                new SloTarget(0.002, null, ComparisonOperator.LESS_THAN_OR_EQUAL, AlertSeverity.CRITICAL, window),
                List.of(),
                120,
                0.90,
                null
        );

        SliDefinition latency = new SliDefinition(
                "latency-p95",
                SliType.LATENCY,
                EvaluationMethod.HISTOGRAM,
                new MetricSourceRef("prometheus-local", "latency_bucket", MetricUnit.MILLISECONDS, 60, null),
                new SloTarget(250.0, 95, ComparisonOperator.LESS_THAN_OR_EQUAL, AlertSeverity.WARNING, window),
                List.of(),
                120,
                0.90,
                null
        );

        MonitoredServiceConfig service = new MonitoredServiceConfig(
                "checkout-api",
                List.of(availability, errorRate, latency),
                AggregationStrategy.WORST_CASE,
                new AggregationConfig(null, null, null),
                null
        );

        return new Policy(
                "checkout-api-policy",
                "1.0.0",
                1,
                Instant.parse("2026-04-18T00:00:00Z"),
                List.of(service),
                "policy-hash"
        );
    }
}
