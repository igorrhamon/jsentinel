package io.sentinel.sre.domain.violation;

public record ErrorBudget(
        double consumedPercent,
        double burnRate,
        double burnRateMultiplier,
        double allowedErrorSeconds,
        double actualErrorSeconds
) {
    public boolean isExhausted() {
        return consumedPercent >= 100.0;
    }
}
