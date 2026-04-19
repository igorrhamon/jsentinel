package io.sentinel.sre.application.analysis;

import io.sentinel.sre.domain.policy.enums.SliType;

/** Projects 30-day error budget consumption from historical breach rate. */
public final class ErrorBudgetProjector {

    private static final long MONTHLY_SECONDS = 30L * 86_400L;
    private static final long DAILY_SECONDS = 86_400L;

    private ErrorBudgetProjector() {}

    public record Projection(
            Double projectedMonthlyBudgetConsumedPercent,
            double projectedBreachesPerDay,
            double basisBreachFraction,
            String note
    ) {}

    /**
     * @param values            raw metric values (finite)
     * @param threshold         suggested SLO threshold
     * @param sliType           determines breach direction
     * @param resolutionSeconds seconds per sample
     * @param evalIntervalSec   evaluation interval (for alert freq estimate)
     * @param sloNominal        nominal SLO target (e.g. 0.999 for availability);
     *                          null when budget denominator undefined (LATENCY standalone)
     */
    public static Projection project(double[] values, double threshold, SliType sliType,
                                     long resolutionSeconds, long evalIntervalSec, Double sloNominal) {
        int n = values.length;
        if (n == 0) return new Projection(null, 0.0, 0.0, "No data");

        long breachCount = 0;
        for (double v : values) {
            if (isBreach(v, threshold, sliType)) breachCount++;
        }

        double r = (double) breachCount / n;
        double breachFreqPerDay = (evalIntervalSec > 0) ? r * ((double) DAILY_SECONDS / evalIntervalSec) : 0.0;

        Double budgetConsumed = null;
        if (sloNominal != null) {
            double allowedBreachFrac = 1.0 - sloNominal;
            if (allowedBreachFrac > 0) {
                // each sample represents resolutionSeconds of time
                double observedBreachFrac = r;
                // projected monthly breach seconds vs allowed
                double projectedBreachSec = observedBreachFrac * MONTHLY_SECONDS;
                double allowedBreachSec = allowedBreachFrac * MONTHLY_SECONDS;
                budgetConsumed = (projectedBreachSec / allowedBreachSec) * 100.0;
            }
        }

        String note = String.format("Based on %d historical samples at %ds resolution", n, resolutionSeconds);
        return new Projection(budgetConsumed, breachFreqPerDay, r, note);
    }

    private static boolean isBreach(double value, double threshold, SliType sliType) {
        return switch (sliType) {
            case AVAILABILITY -> value < threshold;
            case ERROR_RATE, LATENCY -> value > threshold;
        };
    }
}
