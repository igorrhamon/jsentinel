package io.sentinel.sre.application.engine;

import io.sentinel.sre.application.executor.PolicyExecutor;
import io.sentinel.sre.domain.evaluation.EvaluationResult;
import io.sentinel.sre.domain.policy.MonitoredServiceConfig;
import io.sentinel.sre.domain.policy.Policy;
import io.sentinel.sre.domain.policy.SliDefinition;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@ApplicationScoped
public class EvaluationEngine {

    private final PolicyExecutor policyExecutor;

    @Inject
    public EvaluationEngine(PolicyExecutor policyExecutor) {
        this.policyExecutor = policyExecutor;
    }

    public List<EvaluationResult> evaluatePolicy(Policy policy, Instant referenceTimestamp) {
        List<EvaluationResult> results = new ArrayList<>();
        for (MonitoredServiceConfig service : policy.services()) {
            results.addAll(evaluateService(policy, service, referenceTimestamp));
        }
        return List.copyOf(results);
    }

    public List<EvaluationResult> evaluateService(Policy policy,
                                                  MonitoredServiceConfig service,
                                                  Instant referenceTimestamp) {
        List<EvaluationResult> results = new ArrayList<>();
        for (SliDefinition sli : service.slis()) {
            results.add(policyExecutor.evaluateSingleSli(policy, service, sli, referenceTimestamp));
        }
        return List.copyOf(results);
    }
}

