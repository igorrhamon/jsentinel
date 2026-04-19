package io.sentinel.sre.application.analysis;

import io.sentinel.sre.domain.analysis.*;
import io.sentinel.sre.domain.policy.enums.SliType;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** Orchestrates the full statistical pipeline for threshold suggestion. */
public class ThresholdAnalyser {

    /** Definition of a suggestion tier: label, quantile level, description. */
    private record TierDef(SuggestionTier tier, double quantile, String description) {}

    private static final TierDef[] UPPER_TIERS = {
        new TierDef(SuggestionTier.CONSERVATIVE, 0.99,  "p99 of fitted distribution — suitable for high-criticality services"),
        new TierDef(SuggestionTier.STANDARD,     0.95,  "p95 of fitted distribution — typical production SLO"),
        new TierDef(SuggestionTier.RELAXED,      0.90,  "p90 of fitted distribution — permissive initial SLO"),
    };

    // Availability uses lower-tail quantiles (minimum acceptable level)
    private static final TierDef[] LOWER_TIERS = {
        new TierDef(SuggestionTier.CONSERVATIVE, 0.001, "p0.1 of fitted distribution (lower bound) — high-criticality availability"),
        new TierDef(SuggestionTier.STANDARD,     0.010, "p1.0 of fitted distribution (lower bound) — standard availability SLO"),
        new TierDef(SuggestionTier.RELAXED,      0.050, "p5.0 of fitted distribution (lower bound) — permissive availability SLO"),
    };

    public ThresholdSuggestionResult analyse(
            double[] rawValues,
            SliType sliType,
            double confidenceLevel,
            int bootstrapSamples,
            long seed,
            long resolutionSeconds,
            long evalIntervalSec,
            Instant windowStart
    ) {
        double[] values = Arrays.stream(rawValues)
                .filter(Double::isFinite)
                .toArray();

        List<String> globalWarnings = new ArrayList<>();
        if (values.length < 30) globalWarnings.add("INSUFFICIENT_SAMPLES");

        DescriptiveStats stats = DescriptiveStats.compute(values);

        DistributionFitter fitter = selectFitter(sliType);
        FittedDistribution fit = fitter.fit(values);
        globalWarnings.addAll(fit.warnings());

        TierDef[] tiers = (sliType == SliType.AVAILABILITY) ? LOWER_TIERS : UPPER_TIERS;
        List<ThresholdSuggestion> suggestions = new ArrayList<>();

        for (TierDef tier : tiers) {
            double theta = fit.quantile(tier.quantile());

            // Bootstrap BCa CI for this quantile
            final double q = tier.quantile();
            long bSeed = seed ^ Double.doubleToLongBits(q);
            BootstrapBCa.Interval ci = BootstrapBCa.compute(
                    values,
                    sample -> fitSameType(sliType, sample).quantile(q),
                    bootstrapSamples,
                    confidenceLevel,
                    bSeed
            );

            // SLO nominal for budget projection
            Double sloNominal = switch (sliType) {
                case AVAILABILITY -> theta;
                case ERROR_RATE -> 1.0 - theta;
                case LATENCY -> null;
            };

            ErrorBudgetProjector.Projection proj = ErrorBudgetProjector.project(
                    values, theta, sliType, resolutionSeconds, evalIntervalSec, sloNominal);

            suggestions.add(new ThresholdSuggestion(
                    tier.tier(), tier.description(), theta,
                    new ConfidenceInterval(ci.lower(), ci.upper(), confidenceLevel),
                    new ErrorBudgetProjection(
                            proj.projectedMonthlyBudgetConsumedPercent(),
                            proj.projectedBreachesPerDay(),
                            proj.basisBreachFraction(),
                            proj.note()
                    )
            ));
        }

        return new ThresholdSuggestionResult(stats, fit, suggestions, List.copyOf(globalWarnings));
    }

    private DistributionFitter selectFitter(SliType type) {
        return switch (type) {
            case AVAILABILITY, ERROR_RATE -> new BetaDistributionFitter();
            case LATENCY -> new LogNormalDistributionFitter();
        };
    }

    private FittedDistribution fitSameType(SliType type, double[] sample) {
        return selectFitter(type).fit(sample);
    }

    // ---- Value objects ----

    public record ThresholdSuggestionResult(
            DescriptiveStats descriptiveStats,
            FittedDistribution fittedDistribution,
            List<ThresholdSuggestion> suggestions,
            List<String> warnings
    ) {}

    public record ThresholdSuggestion(
            SuggestionTier label,
            String description,
            double targetValue,
            ConfidenceInterval confidenceInterval,
            ErrorBudgetProjection errorBudgetProjection
    ) {}

    public record ConfidenceInterval(double lower, double upper, double level) {}

    public record ErrorBudgetProjection(
            Double projectedMonthlyBudgetConsumedPercent,
            double projectedBreachesPerDay,
            double basisBreachFraction,
            String note
    ) {}
}
