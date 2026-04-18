package io.sentinel.sre.application.executor;

import io.sentinel.sre.domain.model.MetricSnapshot;
import io.sentinel.sre.domain.policy.MetricSourceRef;

import java.time.Instant;

public interface MetricsProvider {
    MetricSnapshot fetch(MetricSourceRef source, Instant windowStart, Instant windowEnd);
}
