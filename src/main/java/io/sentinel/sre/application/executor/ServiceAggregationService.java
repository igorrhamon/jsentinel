package io.sentinel.sre.application.executor;

import io.sentinel.sre.domain.evaluation.EvaluationResult;
import io.sentinel.sre.domain.evaluation.EvaluationStatus;
import io.sentinel.sre.domain.policy.MonitoredServiceConfig;
import jakarta.enterprise.context.ApplicationScoped;

import java.util.List;
import java.util.Map;

@ApplicationScoped
public class ServiceAggregationService {

    public EvaluationStatus aggregate(MonitoredServiceConfig service, List<EvaluationResult> results) {
        if (results == null || results.isEmpty()) {
            return EvaluationStatus.UNKNOWN;
        }

        return switch (service.aggregationStrategy()) {
            case WORST_CASE -> worstCase(results);
            case WEIGHTED -> weighted(service, results);
            case QUORUM -> quorum(service, results);
        };
    }

    private EvaluationStatus worstCase(List<EvaluationResult> results) {
        boolean hasUnknown = false;
        for (EvaluationResult result : results) {
            if (result.status() == EvaluationStatus.DEGRADED) {
                return EvaluationStatus.DEGRADED;
            }
            if (result.status() == EvaluationStatus.UNKNOWN) {
                hasUnknown = true;
            }
        }
        return hasUnknown ? EvaluationStatus.UNKNOWN : EvaluationStatus.HEALTHY;
    }

    private EvaluationStatus weighted(MonitoredServiceConfig service, List<EvaluationResult> results) {
        if (service.aggregationConfig() == null || service.aggregationConfig().weights() == null) {
            return worstCase(results);
        }
        Map<String, Double> weights = service.aggregationConfig().weights();
        double weightedScore = 0.0;
        double weightSum = 0.0;

        for (EvaluationResult result : results) {
            double weight = weights.getOrDefault(result.sliId(), 0.0);
            if (weight <= 0.0) {
                continue;
            }
            weightedScore += weight * score(result.status());
            weightSum += weight;
        }

        if (weightSum <= 0.0) {
            return worstCase(results);
        }

        double normalizedScore = weightedScore / weightSum;
        if (normalizedScore >= 0.95) {
            return EvaluationStatus.HEALTHY;
        }
        if (normalizedScore >= 0.60) {
            return EvaluationStatus.UNKNOWN;
        }
        return EvaluationStatus.DEGRADED;
    }

    private EvaluationStatus quorum(MonitoredServiceConfig service, List<EvaluationResult> results) {
        int total = results.size();
        int healthy = (int) results.stream().filter(result -> result.status() == EvaluationStatus.HEALTHY).count();
        int degraded = (int) results.stream().filter(result -> result.status() == EvaluationStatus.DEGRADED).count();

        int required;
        if (service.aggregationConfig() != null && service.aggregationConfig().quorumCount() != null) {
            required = service.aggregationConfig().quorumCount();
        } else if (service.aggregationConfig() != null && service.aggregationConfig().quorumFraction() != null) {
            required = (int) Math.ceil(total * service.aggregationConfig().quorumFraction());
        } else {
            required = total;
        }

        if (healthy >= required) {
            return EvaluationStatus.HEALTHY;
        }
        if (degraded >= required) {
            return EvaluationStatus.DEGRADED;
        }
        return EvaluationStatus.UNKNOWN;
    }

    private double score(EvaluationStatus status) {
        return switch (status) {
            case HEALTHY -> 1.0;
            case UNKNOWN -> 0.5;
            case DEGRADED -> 0.0;
        };
    }
}
