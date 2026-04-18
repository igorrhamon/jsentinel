package io.sentinel.sre.application.executor;

import io.sentinel.sre.application.engine.TraceabilityHashService;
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
import io.sentinel.sre.domain.policy.enums.EvaluationMethod;
import io.sentinel.sre.domain.policy.enums.SliType;
import io.sentinel.sre.domain.policy.enums.WindowAlignment;
import io.sentinel.sre.domain.policy.enums.WindowType;
import io.sentinel.sre.domain.sli.AvailabilitySliEvaluator;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

class PolicyExecutorSingleSliTest {

    @Test
    void shouldReturnDeterministicResultForSameInput() {
        Instant reference = Instant.parse("2026-04-18T12:00:00Z");
        Policy policy = policy(0.999);
        MonitoredServiceConfig service = policy.services().getFirst();
        SliDefinition sli = service.slis().getFirst();

        MetricSnapshot snapshot = snapshot(reference.minusSeconds(1800), reference, 1.0, "snapshot-abc");
        MetricsProvider provider = (source, start, end) -> snapshot;

        PolicyExecutor executor = new PolicyExecutor(
                new WindowManager(),
                provider,
                new TraceabilityHashService(),
                new AvailabilitySliEvaluator()
        );

        EvaluationResult first = executor.evaluateSingleSli(policy, service, sli, reference);
        EvaluationResult second = executor.evaluateSingleSli(policy, service, sli, reference);

        assertEquals(first, second);
        assertEquals(EvaluationStatus.HEALTHY, first.status());
        assertNotNull(first.traceabilityHash());
    }

    @Test
    void shouldReturnDegradedWhenAvailabilityIsBelowTarget() {
        Instant reference = Instant.parse("2026-04-18T12:00:00Z");
        Policy policy = policy(0.999);
        MonitoredServiceConfig service = policy.services().getFirst();
        SliDefinition sli = service.slis().getFirst();

        MetricSnapshot snapshot = snapshot(reference.minusSeconds(1800), reference, 0.95, "snapshot-def");
        MetricsProvider provider = (source, start, end) -> snapshot;

        PolicyExecutor executor = new PolicyExecutor(
                new WindowManager(),
                provider,
                new TraceabilityHashService(),
                new AvailabilitySliEvaluator()
        );

        EvaluationResult result = executor.evaluateSingleSli(policy, service, sli, reference);

        assertEquals(EvaluationStatus.DEGRADED, result.status());
    }

    @Test
    void shouldReturnUnknownWhenNoMetricDataExists() {
        Instant reference = Instant.parse("2026-04-18T12:00:00Z");
        Policy policy = policy(0.999);
        MonitoredServiceConfig service = policy.services().getFirst();
        SliDefinition sli = service.slis().getFirst();

        MetricSnapshot snapshot = new MetricSnapshot(
                "prometheus-local",
                reference.minusSeconds(60),
                reference.minusSeconds(10),
                List.of(),
                List.of(),
                null,
                null,
                "snapshot-empty"
        );
        MetricsProvider provider = (source, start, end) -> snapshot;

        PolicyExecutor executor = new PolicyExecutor(
                new WindowManager(),
                provider,
                new TraceabilityHashService(),
                new AvailabilitySliEvaluator()
        );

        EvaluationResult result = executor.evaluateSingleSli(policy, service, sli, reference);

        assertEquals(EvaluationStatus.UNKNOWN, result.status());
        assertEquals("insufficient_coverage", result.annotations().getFirst().detail().get("reason"));
    }

    private Policy policy(double target) {
        WindowSpec window = new WindowSpec(WindowType.ROLLING, 1800, WindowAlignment.POLICY_ALIGNED, 120, 0.90);
        SloTarget slo = new SloTarget(target, null, null, AlertSeverity.CRITICAL, window);
        SliDefinition sli = new SliDefinition(
                "availability",
                SliType.AVAILABILITY,
                EvaluationMethod.RATIO,
                new io.sentinel.sre.domain.policy.MetricSourceRef(
                        "prometheus-local",
                        "sum(rate(up[5m]))",
                        io.sentinel.sre.domain.policy.enums.MetricUnit.RATIO,
                        60,
                        new LabelSchema(List.of("service"), 10, io.sentinel.sre.domain.policy.enums.CardinalityExceededAction.ANNOTATE)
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

    private MetricSnapshot snapshot(Instant start, Instant end, double value, String hash) {
        return new MetricSnapshot(
                "prometheus-local",
                start,
                end,
                List.of(
                        new MetricPoint(start.plusSeconds(600), value, java.util.Map.of("service", "checkout-api")),
                        new MetricPoint(start.plusSeconds(1200), value, java.util.Map.of("service", "checkout-api"))
                ),
                List.of(),
                null,
                null,
                hash
        );
    }
}
