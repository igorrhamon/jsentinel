package io.sentinel.sre.contract;

import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import io.sentinel.sre.domain.evaluation.EvaluationStatus;
import io.sentinel.sre.infrastructure.telemetry.SentinelMetrics;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertNotNull;

class MetricsContractTest {

    @Test
    void shouldExposeAllContractedMetricNames() {
        SimpleMeterRegistry registry = new SimpleMeterRegistry();
        SentinelMetrics metrics = new SentinelMetrics(registry);

        var evalSample = metrics.startEvaluationSample();
        metrics.stopEvaluationSample(evalSample, "policy-a", "checkout-api", "availability", EvaluationStatus.HEALTHY);

        var fetchSample = metrics.startMetricFetchSample();
        metrics.stopMetricFetchSample(fetchSample, "prometheus-local");

        metrics.incrementEvaluation("policy-a", "checkout-api", "availability", EvaluationStatus.HEALTHY);
        metrics.incrementUnknownReason("policy-a", "checkout-api", "availability", "insufficient_coverage");
        metrics.incrementAlertDispatched("policy-a", "webhook-default", "critical");
        metrics.incrementAlertSuppressed("policy-a", "webhook-default", "critical");
        metrics.incrementPolicyReload("policy-a", "success");
        metrics.incrementNormalizationEvent("unit_conversion", "policy-a");
        metrics.setPolicyActive("policy-a", "1.0.0", true);

        assertNotNull(registry.find("sentinel_evaluation_duration_seconds").meter());
        assertNotNull(registry.find("sentinel_evaluation_total").meter());
        assertNotNull(registry.find("sentinel_evaluation_unknown_total").meter());
        assertNotNull(registry.find("sentinel_alert_dispatched_total").meter());
        assertNotNull(registry.find("sentinel_alert_suppressed_total").meter());
        assertNotNull(registry.find("sentinel_policy_reload_total").meter());
        assertNotNull(registry.find("sentinel_normalization_events_total").meter());
        assertNotNull(registry.find("sentinel_metric_fetch_duration_seconds").meter());
        assertNotNull(registry.find("sentinel_policy_active").meter());
    }
}
