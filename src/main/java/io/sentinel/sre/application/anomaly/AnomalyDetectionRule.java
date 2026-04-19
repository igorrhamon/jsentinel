package io.sentinel.sre.application.anomaly;

import java.time.Duration;

public record AnomalyDetectionRule(
        String ruleId,
        String metricQuery,
        String metricSourceId,
        Duration baselineWindow,
        Duration detectionWindow,
        int minSampleCount,
        double scrapeIntervalSeconds,
        Double spikeThreshold,
        Double deviationThresholdPercent,
        Double absoluteDeviationThreshold,
        Integer minDurationSamples,
        Double trendSlopeThreshold,
        double criticalThresholdPercent,
        double highThresholdPercent,
        double mediumThresholdPercent
) {
    public void validate() {
        if (spikeThreshold == null && deviationThresholdPercent == null && trendSlopeThreshold == null) {
            throw new IllegalStateException(
                    "At least one detector threshold must be declared in rule: " + ruleId);
        }
    }
}
