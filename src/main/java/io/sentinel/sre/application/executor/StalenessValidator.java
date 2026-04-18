package io.sentinel.sre.application.executor;

import io.sentinel.sre.domain.model.MetricPoint;
import io.sentinel.sre.domain.model.MetricSnapshot;
import io.sentinel.sre.domain.policy.SliDefinition;
import jakarta.enterprise.context.ApplicationScoped;

import java.time.Instant;
import java.util.Comparator;
import java.util.Optional;

@ApplicationScoped
public class StalenessValidator {

    public boolean isFresh(MetricSnapshot snapshot, Instant referenceTimestamp, SliDefinition sli) {
        if (snapshot == null) {
            return false;
        }

        Optional<Instant> latestPoint = snapshot.points() == null
                ? Optional.empty()
                : snapshot.points().stream()
                .filter(point -> point != null)
                .map(MetricPoint::timestamp)
                .max(Comparator.naturalOrder());

        Instant latest = latestPoint.orElse(snapshot.actualEnd());
        if (snapshot.actualEnd() != null && (latest == null || snapshot.actualEnd().isAfter(latest))) {
            latest = snapshot.actualEnd();
        }
        if (latest == null) {
            return false;
        }

        Instant stalenessThreshold = referenceTimestamp.minusSeconds(sli.stalenessThresholdSeconds());
        return !latest.isBefore(stalenessThreshold);
    }
}
