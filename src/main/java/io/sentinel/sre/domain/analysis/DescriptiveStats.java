package io.sentinel.sre.domain.analysis;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;

public record DescriptiveStats(
        int n,
        double mean,
        double variance,
        double stdDev,
        double skewness,
        double excessKurtosis,
        Map<Double, Double> percentiles
) {

    private static final double[] QUANTILE_KEYS = {0.50, 0.90, 0.95, 0.99, 0.999};

    public static DescriptiveStats compute(double[] values) {
        if (values == null || values.length == 0) throw new IllegalArgumentException("Empty sample");
        int n = values.length;

        double sum = 0.0;
        for (double v : values) sum += v;
        double mean = sum / n;

        double m2 = 0.0, m3 = 0.0, m4 = 0.0;
        for (double v : values) {
            double d = v - mean;
            double d2 = d * d;
            m2 += d2;
            m3 += d2 * d;
            m4 += d2 * d2;
        }

        double variance = (n > 1) ? m2 / (n - 1) : 0.0;
        double stdDev = Math.sqrt(variance);

        double skewness = 0.0;
        double excessKurtosis = 0.0;
        if (n >= 3 && stdDev > 0) {
            // Fisher G1 skewness
            skewness = ((double) n / ((n - 1.0) * (n - 2.0))) * (m3 / Math.pow(stdDev, 3));
        }
        if (n >= 4 && stdDev > 0) {
            // Fisher G2 excess kurtosis
            double k = ((double) n * (n + 1)) / ((n - 1.0) * (n - 2.0) * (n - 3.0))
                    * (m4 / (stdDev * stdDev * stdDev * stdDev))
                    - 3.0 * (n - 1.0) * (n - 1.0) / ((n - 2.0) * (n - 3.0));
            excessKurtosis = k;
        }

        double[] sorted = Arrays.copyOf(values, n);
        Arrays.sort(sorted);

        Map<Double, Double> percentiles = new LinkedHashMap<>();
        for (double q : QUANTILE_KEYS) {
            percentiles.put(q, EmpiricalQuantile.compute(sorted, q));
        }

        return new DescriptiveStats(n, mean, variance, stdDev, skewness, excessKurtosis, percentiles);
    }
}
