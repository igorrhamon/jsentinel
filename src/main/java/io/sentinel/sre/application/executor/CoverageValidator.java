package io.sentinel.sre.application.executor;

import io.sentinel.sre.application.window.WindowBoundary;
import io.sentinel.sre.domain.model.MetricSnapshot;
import io.sentinel.sre.domain.policy.SliDefinition;
import jakarta.enterprise.context.ApplicationScoped;

import java.time.Duration;

@ApplicationScoped
public class CoverageValidator {

    public boolean hasMinimumCoverage(MetricSnapshot snapshot, WindowBoundary boundary, SliDefinition sli) {
        if (snapshot == null || snapshot.actualStart() == null || snapshot.actualEnd() == null) {
            return true;
        }

        double threshold = resolveCoverageThreshold(sli);
        if (threshold <= 0.0) {
            return true;
        }

        long windowSeconds = Math.max(1, Duration.between(boundary.start(), boundary.end()).getSeconds());
        long availableSeconds = Math.max(0, Duration.between(snapshot.actualStart(), snapshot.actualEnd()).getSeconds());
        double coverage = (double) availableSeconds / (double) windowSeconds;
        return coverage >= threshold;
    }

    private double resolveCoverageThreshold(SliDefinition sli) {
        if (sli.slo() != null && sli.slo().window() != null && sli.slo().window().minCoverageOverride() != null) {
            return sli.slo().window().minCoverageOverride();
        }
        return sli.minCoverage() == null ? 0.0 : sli.minCoverage();
    }
}
