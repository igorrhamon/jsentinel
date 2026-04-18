package io.sentinel.sre.domain.model;

public record HistogramBucket(
        double upperBoundInclusive,
        long count
) {
}
