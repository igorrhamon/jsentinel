package io.sentinel.sre.application.violation;

import io.sentinel.sre.domain.evaluation.EvaluationResult;
import io.sentinel.sre.domain.policy.enums.SliType;
import io.sentinel.sre.domain.violation.ErrorBudget;
import jakarta.enterprise.context.ApplicationScoped;

import java.time.Duration;
import java.util.Optional;

@ApplicationScoped
public class ErrorBudgetCalculator {

    public Optional<ErrorBudget> calculate(EvaluationResult result, Duration windowDuration) {
        if (result.measuredValue() == null) {
            return Optional.empty();
        }

        double measured = result.measuredValue();
        double target = result.targetValue();
        double windowSeconds = windowDuration.toSeconds();

        double allowedErrorSeconds;
        double actualErrorSeconds;
        double consumedPercent;

        if (result.sliType() == SliType.AVAILABILITY) {
            allowedErrorSeconds = (1.0 - target) * windowSeconds;
            actualErrorSeconds = (1.0 - measured) * windowSeconds;
            consumedPercent = allowedErrorSeconds <= 0
                    ? (actualErrorSeconds > 0 ? Double.POSITIVE_INFINITY : 0.0)
                    : (actualErrorSeconds / allowedErrorSeconds) * 100.0;
        } else {
            // ERROR_RATE, LATENCY: target is the allowed error fraction
            allowedErrorSeconds = target * windowSeconds;
            actualErrorSeconds = measured * windowSeconds;
            consumedPercent = target <= 0 ? 0.0 : (measured / target) * 100.0;
        }

        // Burn rate: actual error fraction / allowed error fraction = consumedPercent / 100
        // burnRateMultiplier = 1.0 means consuming budget exactly at the allowed rate
        double burnRateMultiplier = consumedPercent / 100.0;
        // burnRate is the actual error fraction per second of window
        double burnRate = windowSeconds <= 0 ? 0.0 : actualErrorSeconds / windowSeconds;

        return Optional.of(new ErrorBudget(
                consumedPercent,
                burnRate,
                burnRateMultiplier,
                allowedErrorSeconds,
                actualErrorSeconds));
    }
}
