package io.sentinel.sre.domain.policy;

import java.util.Map;

public record AggregationConfig(
        Map<String, Double> weights,
        Double quorumFraction,
        Integer quorumCount
) {
}
