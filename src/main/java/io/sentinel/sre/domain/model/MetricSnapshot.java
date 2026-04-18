package io.sentinel.sre.domain.model;

import java.time.Instant;
import java.util.List;

public record MetricSnapshot(
        String sourceId,
        Instant actualStart,
        Instant actualEnd,
        List<MetricPoint> points,
        List<HistogramBucket> buckets,
        Long count,
        Double sum,
        String snapshotHash
) {
}
