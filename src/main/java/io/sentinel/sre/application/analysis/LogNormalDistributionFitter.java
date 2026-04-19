package io.sentinel.sre.application.analysis;

import io.sentinel.sre.domain.analysis.*;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

/** Log-Normal distribution via MLE on log-transformed data. */
public class LogNormalDistributionFitter implements DistributionFitter {

    @Override
    public FittedDistribution fit(double[] values) {
        List<String> warnings = new ArrayList<>();

        // Filter non-positive values
        double[] valid = Arrays.stream(values).filter(v -> v > 0 && Double.isFinite(v)).toArray();
        if (valid.length < values.length) warnings.add("NON_POSITIVE_EXCLUDED");
        if (valid.length == 0) {
            warnings.add("ZERO_VARIANCE");
            double[] sorted = Arrays.copyOf(values, values.length);
            Arrays.sort(sorted);
            return empiricalFallback(sorted, warnings);
        }

        double[] logY = Arrays.stream(valid).map(Math::log).toArray();
        int n = logY.length;

        double muY = 0.0;
        for (double v : logY) muY += v;
        muY /= n;

        double var = 0.0;
        for (double v : logY) var += (v - muY) * (v - muY);
        var = (n > 1) ? var / (n - 1) : 0.0;
        double sigmaY = Math.sqrt(var);

        if (sigmaY == 0.0) {
            warnings.add("ZERO_VARIANCE");
            double[] sorted = Arrays.copyOf(values, values.length);
            Arrays.sort(sorted);
            return empiricalFallback(sorted, warnings);
        }

        final double muF = muY;
        final double sigmaF = sigmaY;

        java.util.function.DoubleUnaryOperator cdf = x -> {
            if (x <= 0) return 0.0;
            double z = (Math.log(x) - muF) / sigmaF;
            return normalCdf(z);
        };
        java.util.function.DoubleUnaryOperator qf = p ->
                Math.exp(muF + ProbitFunction.compute(p) * sigmaF);

        double ks = KolmogorovSmirnovStat.compute(values, cdf);
        FitQualityLabel label = KolmogorovSmirnovStat.qualityLabel(ks);
        if (label == FitQualityLabel.POOR) warnings.add("POOR_FIT");

        return new FittedDistribution(
                DistributionType.LOG_NORMAL,
                Map.of("muY", muY, "sigmaY", sigmaY),
                ks, label, List.copyOf(warnings),
                cdf, qf
        );
    }

    private FittedDistribution empiricalFallback(double[] sorted, List<String> warnings) {
        return new FittedDistribution(
                DistributionType.EMPIRICAL,
                Map.of(),
                1.0, FitQualityLabel.POOR, List.copyOf(warnings),
                x -> (double) upperRank(sorted, x) / sorted.length,
                p -> EmpiricalQuantile.compute(sorted, p)
        );
    }

    private static int upperRank(double[] sorted, double x) {
        int lo = 0, hi = sorted.length;
        while (lo < hi) {
            int mid = (lo + hi) >>> 1;
            if (sorted[mid] <= x) lo = mid + 1; else hi = mid;
        }
        return lo;
    }

    /** Standard normal CDF (Abramowitz & Stegun 26.2.17). */
    static double normalCdf(double x) {
        if (x > 8) return 1.0;
        if (x < -8) return 0.0;
        double t = 1.0 / (1.0 + 0.2316419 * Math.abs(x));
        double poly = t * (0.319381530 + t * (-0.356563782 + t * (1.781477937
                + t * (-1.821255978 + t * 1.330274429))));
        double phi = Math.exp(-0.5 * x * x) / Math.sqrt(2 * Math.PI);
        double cdf = 1.0 - phi * poly;
        return x >= 0 ? cdf : 1.0 - cdf;
    }
}
