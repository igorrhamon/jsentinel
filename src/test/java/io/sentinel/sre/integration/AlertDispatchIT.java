package io.sentinel.sre.integration;

import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import io.sentinel.sre.application.alert.AlertDecisionService;
import io.sentinel.sre.application.alert.AlertDeduplicator;
import io.sentinel.sre.application.alert.AlertDispatcher;
import io.sentinel.sre.application.alert.AlertPayload;
import io.sentinel.sre.application.alert.AlertRateLimiter;
import io.sentinel.sre.domain.evaluation.EvaluationResult;
import io.sentinel.sre.domain.evaluation.EvaluationStatus;
import io.sentinel.sre.domain.evaluation.NormalizationRecord;
import io.sentinel.sre.domain.policy.AlertRule;
import io.sentinel.sre.domain.policy.MonitoredServiceConfig;
import io.sentinel.sre.domain.policy.Policy;
import io.sentinel.sre.domain.policy.RateLimit;
import io.sentinel.sre.domain.policy.SliDefinition;
import io.sentinel.sre.domain.policy.SloTarget;
import io.sentinel.sre.domain.policy.WindowSpec;
import io.sentinel.sre.domain.policy.enums.AggregationStrategy;
import io.sentinel.sre.domain.policy.enums.AlertSeverity;
import io.sentinel.sre.domain.policy.enums.DedupKeyField;
import io.sentinel.sre.domain.policy.enums.EvaluationMethod;
import io.sentinel.sre.domain.policy.enums.MetricUnit;
import io.sentinel.sre.domain.policy.enums.SliType;
import io.sentinel.sre.domain.policy.enums.WindowAlignment;
import io.sentinel.sre.domain.policy.enums.WindowType;
import io.sentinel.sre.infrastructure.telemetry.SentinelMetrics;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class AlertDispatchIT {

    @Test
    void shouldDispatchOncePerWindowAndAgainOnNextWindow() {
        RecordingDispatcher dispatcher = new RecordingDispatcher();
        AlertDecisionService decisionService = new AlertDecisionService(
                new AlertDeduplicator(),
                new AlertRateLimiter(),
                () -> Instant.parse("2026-04-18T12:00:00Z"),
                new SentinelMetrics(new SimpleMeterRegistry()),
                List.of(dispatcher)
        );

        Policy policy = policy();
        MonitoredServiceConfig service = policy.services().getFirst();

        EvaluationResult first = degradedResult(Instant.parse("2026-04-18T11:30:00Z"), Instant.parse("2026-04-18T12:00:00Z"));
        EvaluationResult duplicate = degradedResult(Instant.parse("2026-04-18T11:30:00Z"), Instant.parse("2026-04-18T12:00:00Z"));
        EvaluationResult nextWindow = degradedResult(Instant.parse("2026-04-18T12:00:00Z"), Instant.parse("2026-04-18T12:30:00Z"));

        decisionService.evaluateAndDispatch(policy, service, List.of(first));
        decisionService.evaluateAndDispatch(policy, service, List.of(duplicate));
        decisionService.evaluateAndDispatch(policy, service, List.of(nextWindow));

        assertEquals(2, dispatcher.payloads.size());
    }

    private Policy policy() {
        WindowSpec window = new WindowSpec(WindowType.ROLLING, 1800, WindowAlignment.POLICY_ALIGNED, 120, 0.9);
        AlertRule rule = new AlertRule(
                "webhook-default",
                AlertSeverity.CRITICAL,
                List.of(
                        DedupKeyField.POLICY_ID,
                        DedupKeyField.EVALUATION_WINDOW_START,
                        DedupKeyField.SLI_TYPE,
                        DedupKeyField.SEVERITY
                ),
                1800,
                new RateLimit(5, 3600)
        );
        SliDefinition sli = new SliDefinition(
                "availability",
                SliType.AVAILABILITY,
                EvaluationMethod.RATIO,
                new io.sentinel.sre.domain.policy.MetricSourceRef("prometheus-local", "availability", MetricUnit.RATIO, 60, null),
                new SloTarget(
                        0.999,
                        null,
                        io.sentinel.sre.domain.policy.enums.ComparisonOperator.GREATER_THAN_OR_EQUAL,
                        AlertSeverity.CRITICAL,
                        window
                ),
                List.of(rule),
                120,
                0.9,
                null
        );
        MonitoredServiceConfig service = new MonitoredServiceConfig(
                "checkout-api",
                List.of(sli),
                AggregationStrategy.WORST_CASE,
                new io.sentinel.sre.domain.policy.AggregationConfig(null, null, null),
                null
        );

        return new Policy("checkout-api-policy", "1.0.0", 1, Instant.parse("2026-04-18T00:00:00Z"), List.of(service), "hash");
    }

    private EvaluationResult degradedResult(Instant start, Instant end) {
        return new EvaluationResult(
                "checkout-api-policy",
                "1.0.0",
                "availability",
                SliType.AVAILABILITY,
                end,
                start,
                end,
                start,
                end,
                0.98,
                0.999,
                EvaluationStatus.DEGRADED,
                "trace-hash",
                List.of(),
                new NormalizationRecord(false, List.of())
        );
    }

    private static class RecordingDispatcher implements AlertDispatcher {

        private final List<AlertPayload> payloads = new ArrayList<>();

        @Override
        public String channelId() {
            return "webhook-default";
        }

        @Override
        public void dispatch(AlertPayload payload) {
            payloads.add(payload);
        }
    }
}
