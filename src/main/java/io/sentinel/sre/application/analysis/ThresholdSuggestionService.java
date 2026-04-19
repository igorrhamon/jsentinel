package io.sentinel.sre.application.analysis;

import io.sentinel.sre.application.policy.PolicyRegistry;
import io.sentinel.sre.domain.policy.MonitoredServiceConfig;
import io.sentinel.sre.domain.policy.Policy;
import io.sentinel.sre.domain.policy.SliDefinition;
import io.sentinel.sre.domain.policy.enums.SliType;
import io.sentinel.sre.infrastructure.metrics.MetricsHistoryFetcher;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.ws.rs.NotFoundException;

import java.time.Duration;
import java.time.Instant;

@ApplicationScoped
public class ThresholdSuggestionService {

    private static final long DEFAULT_EVAL_INTERVAL_SEC = 60L;

    @Inject
    PolicyRegistry policyRegistry;

    @Inject
    MetricsHistoryFetcher historyFetcher;

    private final ThresholdAnalyser analyser = new ThresholdAnalyser();

    public ThresholdSuggestionReport suggest(
            String policyId,
            String serviceName,
            String sliId,
            Duration historyWindow,
            double confidenceLevel,
            int bootstrapSamples
    ) {
        Policy policy = policyRegistry.findById(policyId)
                .orElseThrow(() -> new NotFoundException("Policy not found: " + policyId));

        MonitoredServiceConfig service = policy.services().stream()
                .filter(s -> s.name().equals(serviceName))
                .findFirst()
                .orElseThrow(() -> new NotFoundException("Service not found: " + serviceName));

        SliDefinition sli = service.slis().stream()
                .filter(s -> s.id().equals(sliId))
                .findFirst()
                .orElseThrow(() -> new NotFoundException("SLI not found: " + sliId));

        io.sentinel.sre.domain.policy.MetricSourceRef sourceRef = sli.metricSource();
        SliType sliType = sli.type();

        Instant windowEnd = Instant.now();
        Instant windowStart = windowEnd.minus(historyWindow);

        double[] values = historyFetcher.fetchValues(sourceRef, historyWindow);
        long resolutionSeconds = historyFetcher.inferResolutionSeconds(sourceRef, historyWindow);

        long seed = (long) policyId.hashCode() * 31 + sliId.hashCode()
                + windowStart.getEpochSecond();

        ThresholdAnalyser.ThresholdSuggestionResult result = analyser.analyse(
                values, sliType, confidenceLevel, bootstrapSamples,
                seed, resolutionSeconds, DEFAULT_EVAL_INTERVAL_SEC, windowStart
        );

        return new ThresholdSuggestionReport(
                policyId, serviceName, sliId, sliType,
                windowStart, windowEnd,
                values.length, resolutionSeconds,
                confidenceLevel,
                result.fittedDistribution(),
                result.descriptiveStats(),
                result.suggestions(),
                result.warnings(),
                sourceRef.sourceId(),
                Instant.now()
        );
    }
}
