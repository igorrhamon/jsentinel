package io.sentinel.sre.application.violation;

import io.sentinel.sre.domain.violation.ErrorBudget;
import io.sentinel.sre.domain.violation.EvidenceSeverity;
import jakarta.enterprise.context.ApplicationScoped;

import java.util.Optional;

@ApplicationScoped
public class SeverityClassifier {

    public EvidenceSeverity classify(Optional<ErrorBudget> budget) {
        if (budget.isEmpty()) {
            return EvidenceSeverity.NONE;
        }
        ErrorBudget b = budget.get();

        if (b.consumedPercent() >= 100.0 || b.burnRateMultiplier() >= 5.0 || b.consumedPercent() >= 80.0) {
            return EvidenceSeverity.CRITICAL;
        }
        if (b.burnRateMultiplier() >= 2.0 || b.consumedPercent() >= 50.0) {
            return EvidenceSeverity.HIGH;
        }
        if (b.burnRateMultiplier() >= 1.0) {
            return EvidenceSeverity.MEDIUM;
        }
        return EvidenceSeverity.LOW;
    }
}
