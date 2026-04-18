package io.sentinel.sre.application.engine;

import io.sentinel.sre.application.executor.PolicyExecutor;
import io.sentinel.sre.application.executor.ServiceAggregationService;
import io.sentinel.sre.application.policy.PolicyRegistry;
import io.sentinel.sre.domain.evaluation.EvaluationResult;
import io.sentinel.sre.domain.evaluation.EvaluationStatus;
import io.sentinel.sre.domain.evaluation.GlobalHealthSnapshot;
import io.sentinel.sre.domain.evaluation.ServiceHealthSummary;
import io.sentinel.sre.domain.policy.MonitoredServiceConfig;
import io.sentinel.sre.domain.policy.Policy;
import io.sentinel.sre.domain.policy.SliDefinition;
import io.sentinel.sre.domain.time.Clock;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

@ApplicationScoped
public class GlobalHealthAggregationService {

    private final PolicyRegistry policyRegistry;
    private final PolicyExecutor policyExecutor;
    private final ServiceAggregationService serviceAggregationService;
    private final Clock clock;

    @Inject
    public GlobalHealthAggregationService(PolicyRegistry policyRegistry,
                                          PolicyExecutor policyExecutor,
                                          ServiceAggregationService serviceAggregationService,
                                          Clock clock) {
        this.policyRegistry = policyRegistry;
        this.policyExecutor = policyExecutor;
        this.serviceAggregationService = serviceAggregationService;
        this.clock = clock;
    }

    public GlobalHealthSnapshot currentSnapshot() {
        Instant reference = clock.now();
        List<ServiceHealthSummary> services = new ArrayList<>();

        for (Policy policy : policyRegistry.list()) {
            for (MonitoredServiceConfig service : policy.services()) {
                List<EvaluationResult> results = new ArrayList<>();
                for (SliDefinition sli : service.slis()) {
                    results.add(policyExecutor.evaluateSingleSli(policy, service, sli, reference));
                }
                EvaluationStatus composite = serviceAggregationService.aggregate(service, results);
                services.add(new ServiceHealthSummary(
                        service.name(),
                        composite,
                        List.copyOf(results),
                        service.aggregationStrategy()
                ));
            }
        }

        services.sort(Comparator.comparing(ServiceHealthSummary::serviceName));
        return new GlobalHealthSnapshot(reference, aggregateGlobalStatus(services), List.copyOf(services));
    }

    public Optional<ServiceHealthSummary> serviceSnapshot(String serviceName) {
        return currentSnapshot().services().stream()
                .filter(summary -> summary.serviceName().equals(serviceName))
                .findFirst();
    }

    private EvaluationStatus aggregateGlobalStatus(List<ServiceHealthSummary> services) {
        if (services.isEmpty()) {
            return EvaluationStatus.UNKNOWN;
        }

        boolean hasUnknown = false;
        for (ServiceHealthSummary summary : services) {
            if (summary.compositeStatus() == EvaluationStatus.DEGRADED) {
                return EvaluationStatus.DEGRADED;
            }
            if (summary.compositeStatus() == EvaluationStatus.UNKNOWN) {
                hasUnknown = true;
            }
        }
        return hasUnknown ? EvaluationStatus.UNKNOWN : EvaluationStatus.HEALTHY;
    }
}
