package io.sentinel.sre.domain.policy;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import java.time.Instant;
import java.util.List;

public record Policy(
        @NotBlank String id,
        @NotBlank String version,
        @Min(1) int schemaVersion,
        @NotNull Instant createdAt,
        @NotEmpty List<@Valid MonitoredServiceConfig> services,
        String configHash
) {
}
