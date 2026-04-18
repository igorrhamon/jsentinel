package io.sentinel.sre.integration;

import io.sentinel.sre.application.engine.EvaluationEngine;
import io.sentinel.sre.application.engine.TraceabilityHashService;
import io.sentinel.sre.application.executor.CoverageValidator;
import io.sentinel.sre.application.executor.MetricsProvider;
import io.sentinel.sre.application.executor.PolicyExecutor;
import io.sentinel.sre.application.executor.SliEvaluatorRegistry;
import io.sentinel.sre.application.executor.StalenessValidator;
import io.sentinel.sre.application.executor.WindowAlignmentResolver;
import io.sentinel.sre.application.window.WindowManager;
import io.sentinel.sre.domain.evaluation.AnnotationType;
import io.sentinel.sre.domain.evaluation.EvaluationResult;
import io.sentinel.sre.domain.evaluation.EvaluationStatus;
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
import io.sentinel.sre.infrastructure.metrics.MetricDescriptorValidator;
import io.sentinel.sre.infrastructure.metrics.MetricsFetchCoordinator;
import io.sentinel.sre.infrastructure.metrics.MetricNormalizer;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DegradedMetricsConditionsIT {

    @Test
    void shouldMarkStaleAsUnknownAndContinueOtherSliEvaluation() {
        Instant reference = Instant.parse("2026-04-18T12:00:00Z");

        MetricsProvider provider = (source, start, end) -> {
            if (source.query().contains("stale")) {
                return new MetricSnapshot(
                        source.sourceId(),
                                                start,
                        end.minusSeconds(300),
                        List.of(new MetricPoint(end.minusSeconds(360), 0.999, Map.of())),
                        List.of(),
                        null,
                        null,
                        "stale"
                );
            }
            return new MetricSnapshot(
                    source.sourceId(),
                    start,
                    end,
                    List.of(
                            new MetricPoint(start.plusSeconds(600), 0.9999, Map.of()),
                            new MetricPoint(start.plusSeconds(1200), 0.9990, Map.of())
                    ),
                    List.of(),
                    null,
                    null,
                    "fresh"
            );
        };

        AvailabilitySliEvaluator availability = new AvailabilitySliEvaluator();
        PolicyExecutor executor = new PolicyExecutor(
                new WindowManager(),
                provider,
                new TraceabilityHashService(),
                availability,
                new SliEvaluatorRegistry(List.of(availability)),
                new MetricNormalizer(),
                new MetricDescriptorValidator(),
                new CoverageValidator(),
                new StalenessValidator(),
                new WindowAlignmentResolver(),
                new MetricsFetchCoordinator(provider)
        );

        EvaluationEngine engine = new EvaluationEngine(executor);
        List<EvaluationResult> results = engine.evaluatePolicy(policy(), reference);

        assertEquals(2, results.size());
        EvaluationResult stale = results.stream().filter(r -> r.sliId().equals("availability-stale")).findFirst().orElseThrow();
        EvaluationResult fresh = results.stream().filter(r -> r.sliId().equals("availability-fresh")).findFirst().orElseThrow();

        assertEquals(EvaluationStatus.UNKNOWN, stale.status());
        assertTrue(stale.annotations().stream().anyMatch(a -> a.type() == AnnotationType.STALE_DATA_REJECTED));
        assertEquals(EvaluationStatus.HEALTHY, fresh.status());
    }

    private Policy policy() {
        WindowSpec window = new WindowSpec(WindowType.ROLLING, 1800, WindowAlignment.POLICY_ALIGNED, 120, 0.9);
        SliDefinition stale = new SliDefinition(
                "availability-stale",
                SliType.AVAILABILITY,
                EvaluationMethod.RATIO,
                new MetricSourceRef("prometheus-local", "availability_stale", MetricUnit.RATIO, 60, null),
                new SloTarget(0.999, null, ComparisonOperator.GREATER_THAN_OR_EQUAL, AlertSeverity.CRITICAL, window),
                List.of(),
                120,
                0.9,
                null
        );
        SliDefinition fresh = new SliDefinition(
                "availability-fresh",
                SliType.AVAILABILITY,
                EvaluationMethod.RATIO,
                new MetricSourceRef("prometheus-local", "availability_fresh", MetricUnit.RATIO, 60, null),
                new SloTarget(0.999, null, ComparisonOperator.GREATER_THAN_OR_EQUAL, AlertSeverity.CRITICAL, window),
                List.of(),
                120,
                0.9,
                null
        );
        MonitoredServiceConfig service = new MonitoredServiceConfig(
                "checkout-api",
                List.of(stale, fresh),
                AggregationStrategy.WORST_CASE,
                new AggregationConfig(null, null, null),
                null
        );
        return new Policy("resilience-policy", "1.0.0", 1, Instant.parse("2026-04-18T00:00:00Z"), List.of(service), "hash");
    }
}
