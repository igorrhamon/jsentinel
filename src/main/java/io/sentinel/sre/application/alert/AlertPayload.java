package io.sentinel.sre.application.alert;

import io.sentinel.sre.domain.policy.enums.AlertSeverity;

import java.time.Instant;

public record AlertPayload(
        String policyId,
        String policyVersion,
        String serviceName,
        String sliId,
        AlertSeverity severity,
        double measuredValue,
        double targetValue,
        Instant windowStart,
        Instant windowEnd,
        String dedupKey
) {
}
