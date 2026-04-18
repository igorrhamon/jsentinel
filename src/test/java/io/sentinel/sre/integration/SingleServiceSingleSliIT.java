package io.sentinel.sre.integration;

import io.quarkus.test.junit.QuarkusTest;
import io.sentinel.sre.application.engine.EvaluationEngine;
import io.sentinel.sre.application.engine.TraceabilityHashService;
import io.sentinel.sre.application.executor.MetricsProvider;
import io.sentinel.sre.application.executor.PolicyExecutor;
import io.sentinel.sre.application.window.WindowManager;
import io.sentinel.sre.domain.evaluation.EvaluationResult;
import io.sentinel.sre.domain.evaluation.EvaluationStatus;
import io.sentinel.sre.domain.model.MetricPoint;
import io.sentinel.sre.domain.model.MetricSnapshot;
import io.sentinel.sre.domain.policy.AggregationConfig;
import io.sentinel.sre.domain.policy.LabelSchema;
import io.sentinel.sre.domain.policy.MonitoredServiceConfig;
import io.sentinel.sre.domain.policy.Policy;
import io.sentinel.sre.domain.policy.SliDefinition;
import io.sentinel.sre.domain.policy.SloTarget;
import io.sentinel.sre.domain.policy.WindowSpec;
import io.sentinel.sre.domain.policy.enums.AggregationStrategy;
import io.sentinel.sre.domain.policy.enums.AlertSeverity;
import io.sentinel.sre.domain.policy.enums.CardinalityExceededAction;
import io.sentinel.sre.domain.policy.enums.EvaluationMethod;
import io.sentinel.sre.domain.policy.enums.MetricUnit;
import io.sentinel.sre.domain.policy.enums.SliType;
import io.sentinel.sre.domain.policy.enums.WindowAlignment;
import io.sentinel.sre.domain.policy.enums.WindowType;
import io.sentinel.sre.domain.sli.AvailabilitySliEvaluator;
import jakarta.inject.Inject;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

@QuarkusTest
class SingleServiceSingleSliIT {

    @Inject
    TraceabilityHashService traceabilityHashService;

    @Test
    void shouldEvaluateSingleServiceSingleSliInQuarkusContext() {
        Instant reference = Instant.parse("2026-04-18T12:00:00Z");

        MetricsProvider provider = (source, start, end) -> new MetricSnapshot(
                "prometheus-local",
                start,
                end,
                List.of(
                        new MetricPoint(start.plusSeconds(600), 1.0, Map.of("service", "checkout-api")),
                        new MetricPoint(start.plusSeconds(1200), 0.9995, Map.of("service", "checkout-api"))
                ),
                List.of(),
                null,
                null,
                "snapshot-it"
        );

        PolicyExecutor executor = new PolicyExecutor(
                new WindowManager(),
                provider,
                traceabilityHashService,
                new AvailabilitySliEvaluator()
        );
        EvaluationEngine engine = new EvaluationEngine(executor);

        List<EvaluationResult> results = engine.evaluatePolicy(policy(), reference);

        assertEquals(1, results.size());
        assertEquals(EvaluationStatus.HEALTHY, results.getFirst().status());
        assertFalse(results.getFirst().traceabilityHash().isBlank());
    }

    private Policy policy() {
        WindowSpec window = new WindowSpec(WindowType.ROLLING, 1800, WindowAlignment.POLICY_ALIGNED, 120, 0.90);
        SloTarget slo = new SloTarget(0.999, null, null, AlertSeverity.CRITICAL, window);
        SliDefinition sli = new SliDefinition(
                "availability",
                SliType.AVAILABILITY,
                EvaluationMethod.RATIO,
                new io.sentinel.sre.domain.policy.MetricSourceRef(
                        "prometheus-local",
                        "sum(rate(up[5m]))",
                        MetricUnit.RATIO,
                        60,
                        new LabelSchema(List.of("service"), 10, CardinalityExceededAction.ANNOTATE)
                ),
                slo,
                List.of(),
                120,
                0.90,
                null
        );
        MonitoredServiceConfig service = new MonitoredServiceConfig(
                "checkout-api",
                List.of(sli),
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
