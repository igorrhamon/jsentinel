package io.sentinel.sre.domain.policy;

import io.sentinel.sre.domain.policy.enums.MetricUnit;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record MetricSourceRef(
        @NotBlank String sourceId,
        @NotBlank String query,
        @NotNull MetricUnit expectedUnit,
        @Min(1) long expectedResolutionSeconds,
        @Valid LabelSchema labelSchema
) {
}
