package io.sentinel.sre.infrastructure.metrics;

import io.sentinel.sre.domain.evaluation.NormalizationDetail;
import io.sentinel.sre.domain.evaluation.NormalizationRecord;
import io.sentinel.sre.domain.policy.MetricSourceRef;
import io.sentinel.sre.domain.policy.enums.MetricUnit;
import jakarta.enterprise.context.ApplicationScoped;

import java.util.List;

@ApplicationScoped
public class MetricNormalizer {

    public NormalizationOutcome normalize(MetricSourceRef metricSource, double value) {
        if (metricSource == null || metricSource.expectedUnit() == null) {
            return new NormalizationOutcome(value, new NormalizationRecord(false, List.of()));
        }

        if (metricSource.expectedUnit() == MetricUnit.SECONDS) {
            double normalized = value * 1000.0;
            return new NormalizationOutcome(
                    normalized,
                    new NormalizationRecord(true, List.of(new NormalizationDetail("SECONDS", "MILLISECONDS", 1000.0)))
            );
        }

        return new NormalizationOutcome(value, new NormalizationRecord(false, List.of()));
    }

    public record NormalizationOutcome(double value, NormalizationRecord record) {
    }
}
