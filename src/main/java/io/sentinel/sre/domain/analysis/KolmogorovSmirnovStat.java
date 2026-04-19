package io.sentinel.sre.domain.analysis;

import java.util.Arrays;
import java.util.function.DoubleUnaryOperator;

/** One-sample Kolmogorov-Smirnov distance D = sup|F̂_N(x) − F_fitted(x)|. */
public final class KolmogorovSmirnovStat {

    private KolmogorovSmirnovStat() {}

    public static double compute(double[] values, DoubleUnaryOperator cdf) {
        if (values == null || values.length == 0) return 1.0;
        double[] sorted = Arrays.copyOf(values, values.length);
        Arrays.sort(sorted);
        int n = sorted.length;
        double d = 0.0;
        for (int i = 0; i < n; i++) {
            double empirical = (double) (i + 1) / n;
            double theoretical = cdf.applyAsDouble(sorted[i]);
            d = Math.max(d, Math.abs(empirical - theoretical));
            // also check from below
            d = Math.max(d, Math.abs((double) i / n - theoretical));
        }
        return d;
    }

    public static FitQualityLabel qualityLabel(double d) {
        if (d < 0.05) return FitQualityLabel.EXCELLENT;
        if (d < 0.10) return FitQualityLabel.GOOD;
        if (d < 0.20) return FitQualityLabel.FAIR;
        return FitQualityLabel.POOR;
    }
}
