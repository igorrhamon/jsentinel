package io.sentinel.sre.application.executor;

import io.sentinel.sre.domain.model.MetricPoint;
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
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class StalenessValidationTest {

    private final StalenessValidator validator = new StalenessValidator();

    @Test
    void shouldRejectStaleMetrics() {
        Instant reference = Instant.parse("2026-04-18T12:00:00Z");
        MetricSnapshot stale = new MetricSnapshot(
                "prometheus-local",
                Instant.parse("2026-04-18T10:00:00Z"),
                Instant.parse("2026-04-18T10:10:00Z"),
                List.of(new MetricPoint(Instant.parse("2026-04-18T10:10:00Z"), 0.99, Map.of())),
                List.of(),
                null,
                null,
                "snapshot"
        );

        assertFalse(validator.isFresh(stale, reference, sli(120)));
    }

    @Test
    void shouldAcceptFreshMetrics() {
        Instant reference = Instant.parse("2026-04-18T12:00:00Z");
        MetricSnapshot fresh = new MetricSnapshot(
                "prometheus-local",
                Instant.parse("2026-04-18T11:59:00Z"),
                Instant.parse("2026-04-18T12:00:00Z"),
                List.of(new MetricPoint(Instant.parse("2026-04-18T11:59:30Z"), 0.99, Map.of())),
                List.of(),
                null,
                null,
                "snapshot"
        );

        assertTrue(validator.isFresh(fresh, reference, sli(120)));
    }

    private SliDefinition sli(long stalenessThresholdSeconds) {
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
                        new WindowSpec(WindowType.ROLLING, 1800, WindowAlignment.POLICY_ALIGNED, 120, 0.9)
                ),
                List.of(),
                stalenessThresholdSeconds,
                0.9,
                null
        );
    }
}
