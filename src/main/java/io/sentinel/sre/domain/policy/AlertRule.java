package io.sentinel.sre.domain.policy;

import io.sentinel.sre.domain.policy.enums.AlertSeverity;
import io.sentinel.sre.domain.policy.enums.DedupKeyField;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import java.util.List;

public record AlertRule(
        @NotBlank String channel,
        @NotNull AlertSeverity severity,
        @NotEmpty List<DedupKeyField> dedupKeyFields,
        @Min(1) long suppressionWindowSeconds,
        @Valid RateLimit rateLimit
) {
}
