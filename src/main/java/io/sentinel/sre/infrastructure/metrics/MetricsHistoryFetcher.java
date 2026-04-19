package io.sentinel.sre.infrastructure.metrics;

import io.sentinel.sre.application.executor.MetricsProvider;
import io.sentinel.sre.domain.model.MetricPoint;
import io.sentinel.sre.domain.model.MetricSnapshot;
import io.sentinel.sre.domain.policy.MetricSourceRef;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import java.time.Duration;
import java.time.Instant;

/** Fetches a full history window from Prometheus for the suggestion engine. */
@ApplicationScoped
public class MetricsHistoryFetcher {

    @Inject
    MetricsProvider metricsProvider;

    /**
     * @return finite metric values from the window; empty on error
     */
    public double[] fetchValues(MetricSourceRef sourceRef, Duration historyWindow) {
        Instant end = Instant.now();
        Instant start = end.minus(historyWindow);
        MetricSnapshot snapshot = metricsProvider.fetch(sourceRef, start, end);
        if (snapshot == null || snapshot.points() == null) return new double[0];
        return snapshot.points().stream()
                .mapToDouble(MetricPoint::value)
                .filter(Double::isFinite)
                .toArray();
    }

    public long inferResolutionSeconds(MetricSourceRef sourceRef, Duration historyWindow) {
        return Math.max(1L, sourceRef.expectedResolutionSeconds());
    }
}
