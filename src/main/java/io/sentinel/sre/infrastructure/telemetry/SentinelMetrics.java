package io.sentinel.sre.infrastructure.telemetry;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import io.sentinel.sre.domain.evaluation.EvaluationStatus;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

@ApplicationScoped
public class SentinelMetrics {

    private final MeterRegistry meterRegistry;
    private final Map<String, AtomicInteger> policyActiveGauges = new ConcurrentHashMap<>();

    @Inject
    public SentinelMetrics(MeterRegistry meterRegistry) {
        this.meterRegistry = meterRegistry;
    }

    public Timer.Sample startEvaluationSample() {
        return Timer.start(meterRegistry);
    }

    public Timer.Sample startMetricFetchSample() {
        return Timer.start(meterRegistry);
    }

    public void stopMetricFetchSample(Timer.Sample sample, String sourceId) {
        sample.stop(Timer.builder("sentinel_metric_fetch_duration_seconds")
                .tag("source_id", valueOrUnknown(sourceId))
                .register(meterRegistry));
    }

    public void stopEvaluationSample(Timer.Sample sample, String policyId, String serviceName, String sliId, EvaluationStatus status) {
        sample.stop(Timer.builder("sentinel_evaluation_duration_seconds")
                .tag("policy_id", valueOrUnknown(policyId))
                .tag("service_name", valueOrUnknown(serviceName))
                .tag("sli_id", valueOrUnknown(sliId))
                .tag("status", status.name().toLowerCase())
                .register(meterRegistry));
    }

    public void incrementEvaluation(String policyId, String serviceName, String sliId, EvaluationStatus status) {
        Counter.builder("sentinel_evaluation_total")
                .tag("policy_id", valueOrUnknown(policyId))
                .tag("service_name", valueOrUnknown(serviceName))
                .tag("sli_id", valueOrUnknown(sliId))
                .tag("status", status.name().toLowerCase())
                .register(meterRegistry)
                .increment();
    }

    public void incrementUnknownReason(String policyId, String serviceName, String sliId, String reason) {
        Counter.builder("sentinel_evaluation_unknown_total")
                .tag("policy_id", valueOrUnknown(policyId))
                .tag("service_name", valueOrUnknown(serviceName))
                .tag("sli_id", valueOrUnknown(sliId))
                .tag("reason", valueOrUnknown(reason))
                .register(meterRegistry)
                .increment();
    }

    public void incrementAlertDispatched(String policyId, String channel, String severity) {
        Counter.builder("sentinel_alert_dispatched_total")
                .tag("policy_id", valueOrUnknown(policyId))
                .tag("channel", valueOrUnknown(channel))
                .tag("severity", valueOrUnknown(severity))
                .register(meterRegistry)
                .increment();
    }

    public void incrementAlertSuppressed(String policyId, String channel, String severity) {
        Counter.builder("sentinel_alert_suppressed_total")
                .tag("policy_id", valueOrUnknown(policyId))
                .tag("channel", valueOrUnknown(channel))
                .tag("severity", valueOrUnknown(severity))
                .register(meterRegistry)
                .increment();
    }

    public void incrementPolicyReload(String policyId, String result) {
        Counter.builder("sentinel_policy_reload_total")
                .tag("policy_id", valueOrUnknown(policyId))
                .tag("result", valueOrUnknown(result))
                .register(meterRegistry)
                .increment();
    }

    public void incrementNormalizationEvent(String type, String policyId) {
        Counter.builder("sentinel_normalization_events_total")
                .tag("type", valueOrUnknown(type))
                .tag("policy_id", valueOrUnknown(policyId))
                .register(meterRegistry)
                .increment();
    }

    public void setPolicyActive(String policyId, String version, boolean active) {
        String key = valueOrUnknown(policyId) + "|" + valueOrUnknown(version);
        AtomicInteger gaugeValue = policyActiveGauges.computeIfAbsent(key, ignored -> {
            AtomicInteger value = new AtomicInteger(0);
            io.micrometer.core.instrument.Gauge.builder("sentinel_policy_active", value, AtomicInteger::get)
                    .tag("policy_id", valueOrUnknown(policyId))
                    .tag("version", valueOrUnknown(version))
                    .register(meterRegistry);
            return value;
        });
        gaugeValue.set(active ? 1 : 0);
    }

    private String valueOrUnknown(String value) {
        return value == null || value.isBlank() ? "unknown" : value;
    }
}
