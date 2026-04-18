package io.sentinel.sre.domain.policy;

import io.sentinel.sre.domain.policy.enums.QuantileMethod;

public record QuantileConfig(
        boolean quantilesPrecomputed,
        Integer percentile,
        QuantileMethod quantileMethod,
        Double errorMargin
) {
}
