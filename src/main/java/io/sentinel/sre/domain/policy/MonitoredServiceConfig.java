package io.sentinel.sre.domain.policy;

import io.sentinel.sre.domain.policy.enums.AggregationStrategy;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import java.util.List;

public record MonitoredServiceConfig(
        @NotBlank String name,
        @NotEmpty List<@Valid SliDefinition> slis,
        @NotNull AggregationStrategy aggregationStrategy,
        @Valid AggregationConfig aggregationConfig,
        StatusSeverityOrder unknownSeverityOrder
) {
}
