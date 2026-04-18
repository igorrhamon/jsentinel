package io.sentinel.sre.application.policy;

import io.sentinel.sre.domain.policy.MonitoredServiceConfig;
import io.sentinel.sre.domain.policy.Policy;
import io.sentinel.sre.domain.policy.SliDefinition;
import io.sentinel.sre.domain.policy.enums.AggregationStrategy;
import io.sentinel.sre.domain.policy.enums.EvaluationMethod;
import io.sentinel.sre.domain.policy.enums.SliType;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

@ApplicationScoped
public class PolicyValidator {

    private final Validator validator;

    @Inject
    public PolicyValidator(Validator validator) {
        this.validator = validator;
    }

    public void validateOrThrow(Policy policy) {
        List<String> violations = validate(policy);
        if (!violations.isEmpty()) {
            throw new PolicyValidationException(violations);
        }
    }

    public List<String> validate(Policy policy) {
        List<String> violations = new ArrayList<>();

        Set<ConstraintViolation<Policy>> beanViolations = validator.validate(policy);
        for (ConstraintViolation<Policy> violation : beanViolations) {
            violations.add(violation.getPropertyPath() + " " + violation.getMessage());
        }

        for (MonitoredServiceConfig service : policy.services()) {
            for (SliDefinition sli : service.slis()) {
                if (sli.type() == SliType.LATENCY && sli.evaluationMethod() == EvaluationMethod.RATIO) {
                    violations.add("Latency SLI cannot use ratio evaluation method");
                }
                if ((sli.type() == SliType.AVAILABILITY || sli.type() == SliType.ERROR_RATE)
                        && (sli.slo().targetValue() < 0.0 || sli.slo().targetValue() > 1.0)) {
                    violations.add("Availability/Error rate target must be in [0,1]");
                }
                if (sli.type() == SliType.LATENCY && sli.slo().targetValue() <= 0.0) {
                    violations.add("Latency target must be greater than 0");
                }
            }

            if (service.aggregationStrategy() == AggregationStrategy.WEIGHTED &&
                    (service.aggregationConfig() == null || service.aggregationConfig().weights() == null || service.aggregationConfig().weights().isEmpty())) {
                violations.add("Weighted aggregation requires weights");
            }

            if (service.aggregationStrategy() == AggregationStrategy.QUORUM &&
                    (service.aggregationConfig() == null ||
                            (service.aggregationConfig().quorumFraction() == null && service.aggregationConfig().quorumCount() == null))) {
                violations.add("Quorum aggregation requires quorumFraction or quorumCount");
            }
        }

        return violations;
    }
}
