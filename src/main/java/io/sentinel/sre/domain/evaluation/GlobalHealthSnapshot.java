package io.sentinel.sre.domain.evaluation;

import java.time.Instant;
import java.util.List;

public record GlobalHealthSnapshot(
        Instant snapshotTimestamp,
        EvaluationStatus globalStatus,
        List<ServiceHealthSummary> services
) {
}
