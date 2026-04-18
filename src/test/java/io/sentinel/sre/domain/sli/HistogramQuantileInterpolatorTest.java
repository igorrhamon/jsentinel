package io.sentinel.sre.domain.sli;

import io.sentinel.sre.domain.model.HistogramBucket;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HistogramQuantileInterpolatorTest {

    private final HistogramQuantileInterpolator interpolator = new HistogramQuantileInterpolator();

    @Test
    void shouldInterpolateP95FromCumulativeHistogram() {
        List<HistogramBucket> buckets = List.of(
                new HistogramBucket(100.0, 50),
                new HistogramBucket(200.0, 90),
                new HistogramBucket(400.0, 100)
        );

        double p95 = interpolator.estimate(buckets, 95).orElseThrow();

        assertEquals(300.0, p95, 0.000001);
    }

    @Test
    void shouldReturnEmptyForMissingBuckets() {
        assertTrue(interpolator.estimate(List.of(), 99).isEmpty());
    }

    @Test
    void shouldFallbackToPreviousFiniteWhenUpperBoundInfinite() {
        List<HistogramBucket> buckets = List.of(
                new HistogramBucket(100.0, 10),
                new HistogramBucket(Double.POSITIVE_INFINITY, 20)
        );

        double p99 = interpolator.estimate(buckets, 99).orElseThrow();

        assertEquals(100.0, p99, 0.000001);
    }
}
