package io.sentinel.sre.application.executor;

import io.sentinel.sre.domain.model.MetricSnapshot;
import io.sentinel.sre.domain.policy.SliDefinition;
import io.sentinel.sre.domain.sli.SliEvaluator;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.inject.Instance;
import jakarta.inject.Inject;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.OptionalDouble;

@ApplicationScoped
public class SliEvaluatorRegistry {

    private final List<SliEvaluator> evaluators;

    @Inject
    public SliEvaluatorRegistry(Instance<SliEvaluator> evaluators) {
        List<SliEvaluator> items = new ArrayList<>();
        evaluators.forEach(items::add);
        this.evaluators = List.copyOf(items);
    }

    public SliEvaluatorRegistry(List<SliEvaluator> evaluators) {
        this.evaluators = List.copyOf(evaluators);
    }

    public Optional<SliEvaluator> find(SliDefinition definition) {
        return evaluators.stream().filter(evaluator -> evaluator.supports(definition)).findFirst();
    }

    public OptionalDouble evaluate(SliDefinition definition, MetricSnapshot snapshot) {
        return find(definition)
                .map(evaluator -> evaluator.evaluate(definition, snapshot))
                .orElseGet(OptionalDouble::empty);
    }
}
