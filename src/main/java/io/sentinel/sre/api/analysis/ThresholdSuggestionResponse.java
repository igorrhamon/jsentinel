package io.sentinel.sre.api.analysis;

import io.sentinel.sre.application.analysis.ThresholdAnalyser;
import io.sentinel.sre.application.analysis.ThresholdSuggestionReport;
import io.sentinel.sre.domain.analysis.DescriptiveStats;
import io.sentinel.sre.domain.analysis.FittedDistribution;
import io.sentinel.sre.domain.policy.enums.SliType;

import java.time.Instant;
import java.util.List;
import java.util.Map;

/**
 * Serialization-safe DTO for {@link ThresholdSuggestionReport}.
 * Excludes non-serializable fields (DoubleUnaryOperator CDF/quantile functions).
 */
public record ThresholdSuggestionResponse(
        String policyId,
        String serviceName,
        String sliId,
        SliType sliType,
        AnalysisWindow analysisWindow,
        int sampleCount,
        long resolutionSeconds,
        double confidenceLevel,
        DistributionFitDto distributionFit,
        DescriptiveStatsDto descriptiveStatistics,
        List<SuggestionDto> suggestions,
        List<String> warnings,
        String metricSourceId,
        Instant computedAt
) {

    public static ThresholdSuggestionResponse from(ThresholdSuggestionReport r) {
        return new ThresholdSuggestionResponse(
                r.policyId(), r.serviceName(), r.sliId(), r.sliType(),
                new AnalysisWindow(r.analysisWindowStart(), r.analysisWindowEnd()),
                r.sampleCount(), r.resolutionSeconds(), r.confidenceLevel(),
                DistributionFitDto.from(r.distributionFit()),
                DescriptiveStatsDto.from(r.descriptiveStatistics()),
                r.suggestions().stream().map(SuggestionDto::from).toList(),
                r.warnings(), r.metricSourceId(), r.computedAt()
        );
    }

    public record AnalysisWindow(Instant start, Instant end) {}

    public record DistributionFitDto(
            String type,
            Map<String, Double> parameters,
            GoodnessOfFit goodnessOfFit,
            List<String> fitWarnings
    ) {
        static DistributionFitDto from(FittedDistribution f) {
            return new DistributionFitDto(
                    f.type().name(),
                    f.parameters(),
                    new GoodnessOfFit(f.ksStatistic(), f.qualityLabel().name()),
                    f.warnings()
            );
        }
    }

    public record GoodnessOfFit(double ksStatistic, String qualityLabel) {}

    public record DescriptiveStatsDto(
            int n, double mean, double stdDev,
            double skewness, double excessKurtosis,
            Map<String, Double> percentiles
    ) {
        static DescriptiveStatsDto from(DescriptiveStats s) {
            Map<String, Double> pcts = Map.of(
                    "p50",  s.percentiles().getOrDefault(0.50, Double.NaN),
                    "p90",  s.percentiles().getOrDefault(0.90, Double.NaN),
                    "p95",  s.percentiles().getOrDefault(0.95, Double.NaN),
                    "p99",  s.percentiles().getOrDefault(0.99, Double.NaN),
                    "p999", s.percentiles().getOrDefault(0.999, Double.NaN)
            );
            return new DescriptiveStatsDto(s.n(), s.mean(), s.stdDev(),
                    s.skewness(), s.excessKurtosis(), pcts);
        }
    }

    public record SuggestionDto(
            String label,
            String description,
            double targetValue,
            CIDto confidenceInterval,
            BudgetProjectionDto errorBudgetProjection
    ) {
        static SuggestionDto from(ThresholdAnalyser.ThresholdSuggestion s) {
            return new SuggestionDto(
                    s.label().name(), s.description(), s.targetValue(),
                    new CIDto(s.confidenceInterval().lower(), s.confidenceInterval().upper(),
                            s.confidenceInterval().level()),
                    new BudgetProjectionDto(
                            s.errorBudgetProjection().projectedMonthlyBudgetConsumedPercent(),
                            s.errorBudgetProjection().projectedBreachesPerDay(),
                            s.errorBudgetProjection().basisBreachFraction(),
                            s.errorBudgetProjection().note()
                    )
            );
        }
    }

    public record CIDto(double lower, double upper, double level) {}

    public record BudgetProjectionDto(
            Double projectedMonthlyBudgetConsumedPercent,
            double projectedBreachesPerDay,
            double basisBreachFraction,
            String note
    ) {}
}
