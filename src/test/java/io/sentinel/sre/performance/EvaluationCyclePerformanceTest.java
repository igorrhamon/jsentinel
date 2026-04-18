package io.sentinel.sre.performance;

import io.sentinel.sre.application.engine.EvaluationEngine;
import io.sentinel.sre.application.engine.TraceabilityHashService;
import io.sentinel.sre.application.executor.CoverageValidator;
import io.sentinel.sre.application.executor.MetricsProvider;
import io.sentinel.sre.application.executor.PolicyExecutor;
import io.sentinel.sre.application.executor.SliEvaluatorRegistry;
import io.sentinel.sre.application.executor.StalenessValidator;
import io.sentinel.sre.application.executor.WindowAlignmentResolver;
import io.sentinel.sre.application.window.WindowManager;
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

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;

class EvaluationCyclePerformanceTest {

    @Test
    void shouldEvaluateHundredCyclesUnderTwoSeconds() {
        MetricsProvider provider = (source, start, end) -> new MetricSnapshot(
                source.sourceId(),
                start,
                end,
                List.of(
                        new MetricPoint(start.plusSeconds(600), 0.999, Map.of()),
                        new MetricPoint(start.plusSeconds(1200), 0.9995, Map.of())
                ),
                List.of(),
                null,
                null,
                "snapshot"
        );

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
        Policy policy = policy();

        assertTimeoutPreemptively(Duration.ofSeconds(2), () -> {
            for (int i = 0; i < 100; i++) {
                engine.evaluatePolicy(policy, Instant.parse("2026-04-18T12:00:00Z").plusSeconds(i));
            }
        });
    }

    private Policy policy() {
        WindowSpec window = new WindowSpec(WindowType.ROLLING, 1800, WindowAlignment.POLICY_ALIGNED, 120, 0.9);
        SliDefinition sli = new SliDefinition(
                "availability",
                SliType.AVAILABILITY,
                EvaluationMethod.RATIO,
                new MetricSourceRef("prometheus-local", "availability", MetricUnit.RATIO, 60, null),
                new SloTarget(0.999, null, ComparisonOperator.GREATER_THAN_OR_EQUAL, AlertSeverity.CRITICAL, window),
                List.of(),
                120,
                0.9,
                null
        );
        MonitoredServiceConfig service = new MonitoredServiceConfig(
                "checkout-api",
                List.of(sli),
                AggregationStrategy.WORST_CASE,
                new AggregationConfig(null, null, null),
                null
        );
        return new Policy("checkout-policy", "1.0.0", 1, Instant.parse("2026-04-18T00:00:00Z"), List.of(service), "hash");
    }
}
