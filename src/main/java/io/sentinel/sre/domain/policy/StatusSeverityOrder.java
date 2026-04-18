package io.sentinel.sre.domain.policy;

public record StatusSeverityOrder(
        String highest,
        String middle,
        String lowest
) {
}
