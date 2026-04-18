package io.sentinel.sre.domain.sli;

import io.sentinel.sre.domain.model.MetricPoint;
import io.sentinel.sre.domain.model.MetricSnapshot;
import io.sentinel.sre.domain.policy.SliDefinition;
import io.sentinel.sre.domain.policy.enums.EvaluationMethod;
import io.sentinel.sre.domain.policy.enums.SliType;
import jakarta.enterprise.context.ApplicationScoped;

import java.util.List;
import java.util.OptionalDouble;

@ApplicationScoped
public class ErrorRateSliEvaluator implements SliEvaluator {

    @Override
    public boolean supports(SliDefinition definition) {
        return definition.type() == SliType.ERROR_RATE
                && definition.evaluationMethod() == EvaluationMethod.RATIO;
    }

    @Override
    public OptionalDouble evaluate(SliDefinition definition, MetricSnapshot snapshot) {
        if (snapshot == null || snapshot.points() == null || snapshot.points().isEmpty()) {
            return OptionalDouble.empty();
        }

        List<MetricPoint> points = snapshot.points();
        double sum = 0.0;
        int count = 0;
        for (MetricPoint point : points) {
            if (point != null && Double.isFinite(point.value())) {
                sum += point.value();
                count++;
            }
        }
        if (count == 0) {
            return OptionalDouble.empty();
        }
        return OptionalDouble.of(sum / count);
    }
}
