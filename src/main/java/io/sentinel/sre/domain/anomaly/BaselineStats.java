package io.sentinel.sre.domain.anomaly;

import java.time.Instant;

public record BaselineStats(
        double mean,
        double stddev,
        int sampleCount,
        double coverage,
        Instant windowStart,
        Instant windowEnd
) {
    public boolean isSufficient(int minSampleCount) {
        return sampleCount >= minSampleCount;
    }

    public AnomalyConfidence confidence(int minSampleCount) {
        if (!isSufficient(minSampleCount)) return AnomalyConfidence.INCONCLUSIVE;
        if (coverage >= 0.80) return AnomalyConfidence.FULL;
        if (coverage >= 0.50) return AnomalyConfidence.PARTIAL;
        return AnomalyConfidence.INCONCLUSIVE;
    }
}
