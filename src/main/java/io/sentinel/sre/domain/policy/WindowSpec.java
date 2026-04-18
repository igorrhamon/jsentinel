package io.sentinel.sre.domain.policy;

import io.sentinel.sre.domain.policy.enums.WindowAlignment;
import io.sentinel.sre.domain.policy.enums.WindowType;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public record WindowSpec(
        @NotNull WindowType type,
        @Min(1) long sizeSeconds,
        @NotNull WindowAlignment alignment,
        @Min(0) long maxAllowedLatenessSeconds,
        @DecimalMin("0.0") @DecimalMax("1.0") Double minCoverageOverride
) {
}
