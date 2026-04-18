package io.sentinel.sre.application.executor;

import io.sentinel.sre.application.window.WindowBoundary;
import io.sentinel.sre.domain.model.MetricSnapshot;
import io.sentinel.sre.domain.policy.SliDefinition;
import io.sentinel.sre.domain.policy.SloTarget;
import io.sentinel.sre.domain.policy.WindowSpec;
import io.sentinel.sre.domain.policy.enums.AlertSeverity;
import io.sentinel.sre.domain.policy.enums.EvaluationMethod;
import io.sentinel.sre.domain.policy.enums.MetricUnit;
import io.sentinel.sre.domain.policy.enums.SliType;
import io.sentinel.sre.domain.policy.enums.WindowAlignment;
import io.sentinel.sre.domain.policy.enums.WindowType;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CoverageValidationTest {

    private final CoverageValidator validator = new CoverageValidator();

    @Test
    void shouldClassifyInsufficientCoverage() {
        WindowBoundary boundary = new WindowBoundary(
                Instant.parse("2026-04-18T11:30:00Z"),
                Instant.parse("2026-04-18T12:00:00Z"),
                Instant.parse("2026-04-18T11:30:00Z"),
                Instant.parse("2026-04-18T12:00:00Z")
        );

        MetricSnapshot partial = new MetricSnapshot(
                "prometheus-local",
                Instant.parse("2026-04-18T11:45:00Z"),
                Instant.parse("2026-04-18T12:00:00Z"),
                List.of(),
                List.of(),
                null,
                null,
                "snapshot"
        );

        assertFalse(validator.hasMinimumCoverage(partial, boundary, sli(0.90)));
    }

    @Test
    void shouldAcceptSufficientCoverage() {
        WindowBoundary boundary = new WindowBoundary(
                Instant.parse("2026-04-18T11:30:00Z"),
                Instant.parse("2026-04-18T12:00:00Z"),
                Instant.parse("2026-04-18T11:30:00Z"),
                Instant.parse("2026-04-18T12:00:00Z")
        );

        MetricSnapshot almostFull = new MetricSnapshot(
                "prometheus-local",
                Instant.parse("2026-04-18T11:31:00Z"),
                Instant.parse("2026-04-18T12:00:00Z"),
                List.of(),
                List.of(),
                null,
                null,
                "snapshot"
        );

        assertTrue(validator.hasMinimumCoverage(almostFull, boundary, sli(0.90)));
    }

    private SliDefinition sli(double minCoverage) {
        return new SliDefinition(
                "availability",
                SliType.AVAILABILITY,
                EvaluationMethod.RATIO,
                new io.sentinel.sre.domain.policy.MetricSourceRef("prometheus-local", "availability", MetricUnit.RATIO, 60, null),
                new SloTarget(
                        0.999,
                        null,
                        io.sentinel.sre.domain.policy.enums.ComparisonOperator.GREATER_THAN_OR_EQUAL,
                        AlertSeverity.CRITICAL,
                        new WindowSpec(WindowType.ROLLING, 1800, WindowAlignment.POLICY_ALIGNED, 120, minCoverage)
                ),
                List.of(),
                120,
                minCoverage,
                null
        );
    }
}
