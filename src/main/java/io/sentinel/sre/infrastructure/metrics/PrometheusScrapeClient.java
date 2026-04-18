package io.sentinel.sre.infrastructure.metrics;

import io.sentinel.sre.application.executor.MetricsProvider;
import io.sentinel.sre.domain.model.MetricSnapshot;
import io.sentinel.sre.domain.policy.MetricSourceRef;
import jakarta.enterprise.context.ApplicationScoped;

import java.time.Instant;
import java.util.List;

@ApplicationScoped
public class PrometheusScrapeClient implements MetricsProvider {

    @Override
    public MetricSnapshot fetch(MetricSourceRef source, Instant windowStart, Instant windowEnd) {
        return new MetricSnapshot(
                source.sourceId(),
                windowStart,
                windowEnd,
                List.of(),
                List.of(),
                null,
                null,
                "empty"
        );
    }
}
