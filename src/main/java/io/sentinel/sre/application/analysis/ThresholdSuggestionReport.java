package io.sentinel.sre.application.analysis;

import io.sentinel.sre.domain.analysis.DescriptiveStats;
import io.sentinel.sre.domain.analysis.FittedDistribution;
import io.sentinel.sre.domain.policy.enums.SliType;

import java.time.Instant;
import java.util.List;

public record ThresholdSuggestionReport(
        String policyId,
        String serviceName,
        String sliId,
        SliType sliType,
        Instant analysisWindowStart,
        Instant analysisWindowEnd,
        int sampleCount,
        long resolutionSeconds,
        double confidenceLevel,
        FittedDistribution distributionFit,
        DescriptiveStats descriptiveStatistics,
        List<ThresholdAnalyser.ThresholdSuggestion> suggestions,
        List<String> warnings,
        String metricSourceId,
        Instant computedAt
) {}
