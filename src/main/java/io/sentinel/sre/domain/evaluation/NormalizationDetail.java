package io.sentinel.sre.domain.evaluation;

public record NormalizationDetail(
        String fromUnit,
        String toUnit,
        double factor
) {
}
