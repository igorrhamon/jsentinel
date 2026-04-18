package io.sentinel.sre.domain.sli;

import io.sentinel.sre.domain.model.MetricSnapshot;
import io.sentinel.sre.domain.policy.SliDefinition;

import java.util.OptionalDouble;

public interface SliEvaluator {

    boolean supports(SliDefinition definition);

    OptionalDouble evaluate(SliDefinition definition, MetricSnapshot snapshot);
}
