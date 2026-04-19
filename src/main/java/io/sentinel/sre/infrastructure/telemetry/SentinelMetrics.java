package io.sentinel.sre.infrastructure.telemetry;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import io.sentinel.sre.domain.anomaly.AnomalyEvidence;
import io.sentinel.sre.domain.evaluation.EvaluationStatus;
import io.sentinel.sre.domain.violation.ViolationEvidence;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

@ApplicationScoped
public class SentinelMetrics {

    private final MeterRegistry meterRegistry;
    private final Map<String, AtomicInteger> policyActiveGauges = new ConcurrentHashMap<>();
    private final Map<String, AtomicReference<Double>> sliBudgetRefs = new ConcurrentHashMap<>();
    private final Map<String, AtomicReference<Double>> serviceBudgetRefs = new ConcurrentHashMap<>();

    @Inject
    public SentinelMetrics(MeterRegistry meterRegistry) {
        this.meterRegistry = meterRegistry;
        // ensure metrics are visible at /q/metrics even before any data is recorded
        Counter.builder("sentinel_metric_snapshot_count")
                .tag("source_id", "unknown")
                .register(meterRegistry);
        Timer.builder("anomaly_detection_duration_seconds")
                .tag("rule_id", "unknown")
                .register(meterRegistry);
        Counter.builder("anomalies_detected_total")
                .tag("rule_id", "unknown")
                .tag("metric_name", "unknown")
                .tag("anomaly_type", "none")
                .tag("severity", "none")
                .register(meterRegistry);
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

    public void incrementMetricSnapshotCount(String sourceId) {
        Counter.builder("sentinel_metric_snapshot_count")
                .tag("source_id", valueOrUnknown(sourceId))
                .register(meterRegistry)
                .increment();
    }

    public void setSliErrorBudgetPercent(String policyId, String serviceName, String sliId, Double percent) {
        String key = valueOrUnknown(policyId) + "|" + valueOrUnknown(serviceName) + "|" + valueOrUnknown(sliId);
        AtomicReference<Double> ref = sliBudgetRefs.computeIfAbsent(key, k -> {
            AtomicReference<Double> r = new AtomicReference<>(Double.NaN);
            Gauge.builder("sentinel_error_budget_percent", r, v -> {
                Double d = v.get();
                return d == null || d.isNaN() ? Double.NaN : d;
            })
                    .tag("policy_id", valueOrUnknown(policyId))
                    .tag("service_name", valueOrUnknown(serviceName))
                    .tag("sli_id", valueOrUnknown(sliId))
                    .register(meterRegistry);
            return r;
        });
        ref.set(percent == null ? Double.NaN : percent);
    }

    public void setServiceErrorBudgetPercent(String serviceName, Double percent) {
        String key = valueOrUnknown(serviceName);
        AtomicReference<Double> ref = serviceBudgetRefs.computeIfAbsent(key, k -> {
            AtomicReference<Double> r = new AtomicReference<>(Double.NaN);
            Gauge.builder("sentinel_error_budget_service_percent", r, v -> {
                Double d = v.get();
                return d == null || d.isNaN() ? Double.NaN : d;
            })
                    .tag("service_name", valueOrUnknown(serviceName))
                    .register(meterRegistry);
            return r;
        });
        ref.set(percent == null ? Double.NaN : percent);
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

    public Timer.Sample startViolationSample() {
        return Timer.start(meterRegistry);
    }

    public void stopViolationSample(Timer.Sample sample, String policyId) {
        sample.stop(Timer.builder("slo_violation_analysis_duration_seconds")
                .tag("policy_id", valueOrUnknown(policyId))
                .register(meterRegistry));
    }

    public void recordViolation(ViolationEvidence evidence) {
        if (evidence.evidenceType() == null) {
            return;
        }
        Counter.builder("slo_violations_total")
                .tag("policy_id", valueOrUnknown(evidence.policyId()))
                .tag("service_id", valueOrUnknown(evidence.serviceId()))
                .tag("sli_id", valueOrUnknown(evidence.sliId()))
                .tag("severity", evidence.severity() != null ? evidence.severity().name().toLowerCase() : "unknown")
                .tag("evidence_type", evidence.evidenceType().name().toLowerCase())
                .register(meterRegistry)
                .increment();
    }

    public Timer.Sample startAnomalySample() {
        return Timer.start(meterRegistry);
    }

    public void stopAnomalySample(Timer.Sample sample, String ruleId) {
        sample.stop(Timer.builder("anomaly_detection_duration_seconds")
                .tag("rule_id", valueOrUnknown(ruleId))
                .register(meterRegistry));
    }

    public void recordAnomaly(AnomalyEvidence evidence) {
        if (evidence.anomalyType() == null) {
            return;
        }
        Counter.builder("anomalies_detected_total")
                .tag("rule_id", valueOrUnknown(evidence.detectionRuleId()))
                .tag("metric_name", valueOrUnknown(evidence.metricName()))
                .tag("anomaly_type", evidence.anomalyType().name().toLowerCase())
                .tag("severity", evidence.severity() != null ? evidence.severity().name().toLowerCase() : "unknown")
                .register(meterRegistry)
                .increment();
    }

    private String valueOrUnknown(String value) {
        return value == null || value.isBlank() ? "unknown" : value;
    }
}
