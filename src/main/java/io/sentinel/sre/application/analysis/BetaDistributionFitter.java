package io.sentinel.sre.application.analysis;

import io.sentinel.sre.domain.analysis.*;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

/**
 * Beta distribution via Method of Moments.
 * Falls back to EMPIRICAL when sample is overdispersed (σ² ≥ μ(1−μ)).
 */
public class BetaDistributionFitter implements DistributionFitter {

    @Override
    public FittedDistribution fit(double[] values) {
        List<String> warnings = new ArrayList<>();

        double[] sorted = Arrays.copyOf(values, values.length);
        Arrays.sort(sorted);
        int n = sorted.length;

        double mean = 0.0;
        for (double v : values) mean += v;
        mean /= n;

        double var = 0.0;
        for (double v : values) var += (v - mean) * (v - mean);
        var = (n > 1) ? var / (n - 1) : 0.0;

        double maxVar = mean * (1.0 - mean);
        if (var >= maxVar || var == 0.0 || mean <= 0.0 || mean >= 1.0) {
            warnings.add("OVERDISPERSED");
            return empiricalFallback(sorted, warnings);
        }

        double kappa = maxVar / var - 1.0;
        double alpha = mean * kappa;
        double beta = (1.0 - mean) * kappa;

        var finalAlpha = alpha;
        var finalBeta = beta;

        DoubleUnaryOperatorCdf cdf = x -> regularizedIncompleteBeta(x, finalAlpha, finalBeta);
        DoubleUnaryOperatorQf qf = p -> betaQuantile(p, finalAlpha, finalBeta, sorted);

        double ks = KolmogorovSmirnovStat.compute(values, cdf::apply);
        FitQualityLabel label = KolmogorovSmirnovStat.qualityLabel(ks);
        if (label == FitQualityLabel.POOR) warnings.add("POOR_FIT");

        return new FittedDistribution(
                DistributionType.BETA,
                Map.of("alpha", alpha, "beta", beta),
                ks, label, List.copyOf(warnings),
                cdf::apply, qf::apply
        );
    }

    private FittedDistribution empiricalFallback(double[] sorted, List<String> warnings) {
        double ks = 1.0;
        return new FittedDistribution(
                DistributionType.EMPIRICAL,
                Map.of(),
                ks, FitQualityLabel.POOR, List.copyOf(warnings),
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

    /** Regularized incomplete beta I_x(a,b) via Lentz continued fraction. */
    static double regularizedIncompleteBeta(double x, double a, double b) {
        if (x <= 0.0) return 0.0;
        if (x >= 1.0) return 1.0;
        // Use symmetry to ensure convergence
        if (x > (a + 1.0) / (a + b + 2.0)) {
            return 1.0 - regularizedIncompleteBeta(1.0 - x, b, a);
        }
        double lbeta = lgamma(a + b) - lgamma(a) - lgamma(b);
        double front = Math.exp(lbeta + a * Math.log(x) + b * Math.log(1.0 - x)) / a;
        return front * lentzCF(x, a, b);
    }

    /** Lentz continued fraction for betacf(x,a,b). */
    private static double lentzCF(double x, double a, double b) {
        final double EPS = 1e-12;
        final int MAX_ITER = 200;
        double fpmin = Double.MIN_NORMAL / EPS;
        double qab = a + b, qap = a + 1.0, qam = a - 1.0;
        double c = 1.0, d = 1.0 - qab * x / qap;
        if (Math.abs(d) < fpmin) d = fpmin;
        d = 1.0 / d;
        double h = d;
        for (int m = 1; m <= MAX_ITER; m++) {
            int m2 = 2 * m;
            double aa = m * (b - m) * x / ((qam + m2) * (a + m2));
            d = 1.0 + aa * d;
            if (Math.abs(d) < fpmin) d = fpmin;
            c = 1.0 + aa / c;
            if (Math.abs(c) < fpmin) c = fpmin;
            d = 1.0 / d;
            h *= d * c;
            aa = -(a + m) * (qab + m) * x / ((a + m2) * (qap + m2));
            d = 1.0 + aa * d;
            if (Math.abs(d) < fpmin) d = fpmin;
            c = 1.0 + aa / c;
            if (Math.abs(c) < fpmin) c = fpmin;
            d = 1.0 / d;
            double del = d * c;
            h *= del;
            if (Math.abs(del - 1.0) < EPS) break;
        }
        return h;
    }

    /** Stirling-based lgamma approximation (Lanczos, g=7). */
    static double lgamma(double z) {
        final double[] G = {0.99999999999980993, 676.5203681218851, -1259.1392167224028,
                771.32342877765313, -176.61502916214059, 12.507343278686905,
                -0.13857109526572012, 9.9843695780195716e-6, 1.5056327351493116e-7};
        if (z < 0.5) return Math.log(Math.PI / Math.sin(Math.PI * z)) - lgamma(1 - z);
        z -= 1;
        double x = G[0];
        for (int i = 1; i < 9; i++) x += G[i] / (z + i);
        double t = z + 7.5;
        return 0.5 * Math.log(2 * Math.PI) + (z + 0.5) * Math.log(t) - t + Math.log(x);
    }

    /** Numerical quantile for Beta via bisection on the CDF. */
    private static double betaQuantile(double p, double alpha, double beta, double[] sortedFallback) {
        if (p <= 0) return 0.0;
        if (p >= 1) return 1.0;
        double lo = 0.0, hi = 1.0, mid;
        for (int i = 0; i < 100; i++) {
            mid = (lo + hi) / 2.0;
            if (regularizedIncompleteBeta(mid, alpha, beta) < p) lo = mid; else hi = mid;
            if (hi - lo < 1e-10) break;
        }
        return (lo + hi) / 2.0;
    }

    @FunctionalInterface interface DoubleUnaryOperatorCdf { double apply(double x); }
    @FunctionalInterface interface DoubleUnaryOperatorQf { double apply(double p); }
}
