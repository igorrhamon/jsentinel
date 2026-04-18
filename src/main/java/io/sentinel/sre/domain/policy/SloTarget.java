package io.sentinel.sre.domain.policy;

import io.sentinel.sre.domain.policy.enums.AlertSeverity;
import io.sentinel.sre.domain.policy.enums.ComparisonOperator;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;

public record SloTarget(
        double targetValue,
        Integer percentile,
        ComparisonOperator comparison,
        @NotNull AlertSeverity severity,
        @NotNull @Valid WindowSpec window
) {
}
