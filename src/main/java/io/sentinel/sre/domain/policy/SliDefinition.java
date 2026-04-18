package io.sentinel.sre.domain.policy;

import io.sentinel.sre.domain.policy.enums.EvaluationMethod;
import io.sentinel.sre.domain.policy.enums.SliType;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.util.List;

public record SliDefinition(
        @NotBlank String id,
        @NotNull SliType type,
        @NotNull EvaluationMethod evaluationMethod,
        @NotNull @Valid MetricSourceRef metricSource,
        @NotNull @Valid SloTarget slo,
        List<@Valid AlertRule> alertRules,
        @Min(1) long stalenessThresholdSeconds,
        @DecimalMin("0.0") @DecimalMax("1.0") Double minCoverage,
        @Valid QuantileConfig quantileConfig
) {
}
