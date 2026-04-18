package io.sentinel.sre.domain.sli;

import io.sentinel.sre.domain.model.HistogramBucket;
import jakarta.enterprise.context.ApplicationScoped;

import java.util.List;
import java.util.OptionalDouble;

@ApplicationScoped
public class HistogramQuantileInterpolator {

    public OptionalDouble estimate(List<HistogramBucket> buckets, int percentile) {
        if (buckets == null || buckets.isEmpty()) {
            return OptionalDouble.empty();
        }
        int boundedPercentile = Math.max(0, Math.min(100, percentile));
        long totalCount = buckets.getLast().count();
        if (totalCount <= 0) {
            return OptionalDouble.empty();
        }

        double rank = (boundedPercentile / 100.0) * totalCount;
        long previousCount = 0L;
        double previousUpper = 0.0;

        for (HistogramBucket bucket : buckets) {
            long currentCount = bucket.count();
            double upper = bucket.upperBoundInclusive();

            if (currentCount >= rank) {
                if (!Double.isFinite(upper)) {
                    return OptionalDouble.of(previousUpper);
                }
                long bucketSamples = currentCount - previousCount;
                if (bucketSamples <= 0) {
                    return OptionalDouble.of(upper);
                }
                double fractionInBucket = (rank - previousCount) / (double) bucketSamples;
                double interpolated = previousUpper + (upper - previousUpper) * fractionInBucket;
                return OptionalDouble.of(interpolated);
            }

            previousCount = currentCount;
            previousUpper = upper;
        }

        double lastUpper = buckets.getLast().upperBoundInclusive();
        return Double.isFinite(lastUpper) ? OptionalDouble.of(lastUpper) : OptionalDouble.of(previousUpper);
    }
}
