package io.sentinel.sre.infrastructure.metrics;

import io.sentinel.sre.application.executor.MetricsProvider;
import io.sentinel.sre.domain.evaluation.AnnotationType;
import io.sentinel.sre.domain.evaluation.EvaluationAnnotation;
import io.sentinel.sre.domain.model.MetricSnapshot;
import io.sentinel.sre.domain.policy.MetricSourceRef;
import io.sentinel.sre.infrastructure.telemetry.SentinelMetrics;
import io.micrometer.core.instrument.Timer;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@ApplicationScoped
public class MetricsFetchCoordinator {

    private final MetricsProvider metricsProvider;
    private final SentinelMetrics sentinelMetrics;

    @Inject
    public MetricsFetchCoordinator(MetricsProvider metricsProvider, SentinelMetrics sentinelMetrics) {
        this.metricsProvider = metricsProvider;
        this.sentinelMetrics = sentinelMetrics;
    }

    public MetricsFetchCoordinator(MetricsProvider metricsProvider) {
        this.metricsProvider = metricsProvider;
        this.sentinelMetrics = null;
    }

    public MetricsFetchResult fetch(MetricSourceRef source, Instant windowStart, Instant windowEnd) {
        Timer.Sample sample = sentinelMetrics == null ? null : sentinelMetrics.startMetricFetchSample();
        try {
            MetricSnapshot snapshot = metricsProvider.fetch(source, windowStart, windowEnd);
            return new MetricsFetchResult(snapshot, List.of());
        } catch (Exception exception) {
            Map<String, String> detail = new LinkedHashMap<>();
            detail.put("reason", "fetch_error");
            detail.put("sourceId", source == null ? "unknown" : source.sourceId());
            EvaluationAnnotation annotation = new EvaluationAnnotation(
                    AnnotationType.PARTIAL_DATA,
                    "Metric fetch failed: " + exception.getMessage(),
                    windowStart,
                    windowEnd,
                    detail
            );
            return new MetricsFetchResult(null, List.of(annotation));
        } finally {
            if (sample != null) {
                sentinelMetrics.stopMetricFetchSample(sample, source == null ? null : source.sourceId());
            }
        }
    }

    public record MetricsFetchResult(
            MetricSnapshot snapshot,
            List<EvaluationAnnotation> annotations
    ) {
    }
}
