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
        @Valid RateLimit rateLimit,
        // Optional error-budget thresholds (percent used) to trigger severities
        Double infoThresholdPercent,
        Double warningThresholdPercent,
        Double criticalThresholdPercent
) {
        public AlertRule(String channel,
                                         AlertSeverity severity,
                                         List<DedupKeyField> dedupKeyFields,
                                         long suppressionWindowSeconds,
                                         RateLimit rateLimit) {
                this(channel, severity, dedupKeyFields, suppressionWindowSeconds, rateLimit, null, null, null);
        }
}
