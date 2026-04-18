package io.sentinel.sre.domain.policy;

import jakarta.validation.constraints.Min;

public record RateLimit(
        @Min(1) int maxDispatches,
        @Min(1) long perWindowSeconds
) {
}
