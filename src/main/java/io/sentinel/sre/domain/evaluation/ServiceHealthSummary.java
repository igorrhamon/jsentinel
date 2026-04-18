package io.sentinel.sre.domain.evaluation;

import io.sentinel.sre.domain.policy.enums.AggregationStrategy;

import java.util.List;

public record ServiceHealthSummary(
        String serviceName,
        EvaluationStatus compositeStatus,
        List<EvaluationResult> sliResults,
        AggregationStrategy aggregationStrategy
) {
}
