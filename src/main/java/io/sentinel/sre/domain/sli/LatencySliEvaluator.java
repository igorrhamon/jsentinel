package io.sentinel.sre.domain.sli;

import io.sentinel.sre.domain.model.MetricPoint;
import io.sentinel.sre.domain.model.MetricSnapshot;
import io.sentinel.sre.domain.policy.SliDefinition;
import io.sentinel.sre.domain.policy.enums.EvaluationMethod;
import io.sentinel.sre.domain.policy.enums.SliType;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import java.util.Comparator;
import java.util.Optional;
import java.util.OptionalDouble;

@ApplicationScoped
public class LatencySliEvaluator implements SliEvaluator {

    private final HistogramQuantileInterpolator interpolator;

    @Inject
    public LatencySliEvaluator(HistogramQuantileInterpolator interpolator) {
        this.interpolator = interpolator;
    }

    @Override
    public boolean supports(SliDefinition definition) {
        if (definition.type() != SliType.LATENCY) {
            return false;
        }
        return definition.evaluationMethod() == EvaluationMethod.HISTOGRAM
                || definition.evaluationMethod() == EvaluationMethod.PRECOMPUTED_QUANTILE;
    }

    @Override
    public OptionalDouble evaluate(SliDefinition definition, MetricSnapshot snapshot) {
        if (snapshot == null) {
            return OptionalDouble.empty();
        }

        if (definition.evaluationMethod() == EvaluationMethod.HISTOGRAM) {
            int percentile = resolvePercentile(definition);
            return interpolator.estimate(snapshot.buckets(), percentile);
        }

        Optional<MetricPoint> latest = snapshot.points() == null
                ? Optional.empty()
                : snapshot.points().stream()
                .filter(point -> point != null && Double.isFinite(point.value()))
                .max(Comparator.comparing(MetricPoint::timestamp));

        return latest.map(point -> OptionalDouble.of(point.value())).orElseGet(OptionalDouble::empty);
    }

    private int resolvePercentile(SliDefinition definition) {
        if (definition.slo() != null && definition.slo().percentile() != null) {
            return definition.slo().percentile();
        }
        if (definition.quantileConfig() != null && definition.quantileConfig().percentile() != null) {
            return definition.quantileConfig().percentile();
        }
        return 99;
    }
}
