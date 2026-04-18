package io.sentinel.sre.domain.model;

import java.time.Instant;
import java.util.Map;

public record MetricPoint(
        Instant timestamp,
        double value,
        Map<String, String> labels
) {
}
