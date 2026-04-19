package io.sentinel.sre.domain.analysis;

import java.util.List;
import java.util.Map;
import java.util.function.DoubleUnaryOperator;

public record FittedDistribution(
        DistributionType type,
        Map<String, Double> parameters,
        double ksStatistic,
        FitQualityLabel qualityLabel,
        List<String> warnings,
        DoubleUnaryOperator cdf,
        DoubleUnaryOperator quantileFunction
) {
    /** Convenience: evaluate CDF at x. */
    public double cdfAt(double x) { return cdf.applyAsDouble(x); }

    /** Convenience: evaluate quantile Q(p). */
    public double quantile(double p) { return quantileFunction.applyAsDouble(p); }
}
