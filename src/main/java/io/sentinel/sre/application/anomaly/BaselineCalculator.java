package io.sentinel.sre.application.anomaly;

import io.sentinel.sre.application.executor.MetricsProvider;
import io.sentinel.sre.domain.anomaly.BaselineStats;
import io.sentinel.sre.domain.model.MetricPoint;
import io.sentinel.sre.domain.model.MetricSnapshot;
import io.sentinel.sre.domain.policy.MetricSourceRef;
import io.sentinel.sre.domain.policy.enums.MetricUnit;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;

@ApplicationScoped
public class BaselineCalculator {

    private final MetricsProvider metricsProvider;
    private final ConcurrentHashMap<String, BaselineStats> cache = new ConcurrentHashMap<>();

    @Inject
    public BaselineCalculator(MetricsProvider metricsProvider) {
        this.metricsProvider = metricsProvider;
    }

    public BaselineStats computeOrGet(AnomalyDetectionRule rule, Instant evaluationTimestamp) {
        Instant detectionStart = evaluationTimestamp.minus(rule.detectionWindow());
        Instant baselineEnd = detectionStart;
        Instant baselineStart = baselineEnd.minus(rule.baselineWindow());

        String cacheKey = rule.metricQuery() + "|" + rule.metricSourceId()
                + "|" + baselineStart.getEpochSecond() + "|" + baselineEnd.getEpochSecond();

        return cache.computeIfAbsent(cacheKey, k -> fetchAndCompute(rule, baselineStart, baselineEnd));
    }

    private BaselineStats fetchAndCompute(AnomalyDetectionRule rule, Instant start, Instant end) {
        MetricSourceRef ref = new MetricSourceRef(
                rule.metricSourceId(), rule.metricQuery(), MetricUnit.RATIO,
                (long) Math.max(1, rule.scrapeIntervalSeconds()), null);
        MetricSnapshot snapshot = metricsProvider.fetch(ref, start, end);

        List<MetricPoint> points = snapshot.points();
        double[] values = points.stream().mapToDouble(MetricPoint::value).toArray();

        return computeStats(values, start, end, rule.scrapeIntervalSeconds());
    }

    BaselineStats computeStats(double[] values, Instant start, Instant end, double scrapeIntervalSeconds) {
        if (values.length == 0) {
            return new BaselineStats(0.0, 0.0, 0, 0.0, start, end);
        }

        double sum = 0;
        for (double v : values) sum += v;
        double mean = sum / values.length;

        double varSum = 0;
        for (double v : values) varSum += (v - mean) * (v - mean);
        double stddev = Math.sqrt(varSum / values.length); // population stddev

        double windowSeconds = Math.max(1, Duration.between(start, end).toSeconds());
        double expectedSamples = windowSeconds / scrapeIntervalSeconds;
        double coverage = Math.min(1.0, values.length / expectedSamples);

        return new BaselineStats(mean, stddev, values.length, coverage, start, end);
    }

    public void invalidateCache() {
        cache.clear();
    }
}
