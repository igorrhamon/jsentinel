package io.sentinel.sre.domain.analysis;

import java.util.Arrays;
import java.util.Random;
import java.util.function.ToDoubleFunction;

/**
 * Bias-Corrected and Accelerated (BCa) bootstrap confidence interval.
 * Reference: Efron & Tibshirani (1994) §14.3.
 */
public final class BootstrapBCa {

    private BootstrapBCa() {}

    public record Interval(double lower, double upper, double level) {}

    /**
     * @param values          raw sample
     * @param estimator       scalar estimator θ(sample)
     * @param B               number of bootstrap resamples
     * @param confidenceLevel e.g. 0.95
     * @param seed            RNG seed (for determinism: hash of policyId+sliId+windowStart)
     */
    public static Interval compute(double[] values, ToDoubleFunction<double[]> estimator,
                                   int B, double confidenceLevel, long seed) {
        int n = values.length;
        double thetaHat = estimator.applyAsDouble(values);

        // Bootstrap resamples
        double[] thetaStars = new double[B];
        Random rng = new Random(seed);
        double[] resample = new double[n];
        for (int b = 0; b < B; b++) {
            for (int i = 0; i < n; i++) resample[i] = values[rng.nextInt(n)];
            thetaStars[b] = estimator.applyAsDouble(resample);
        }
        Arrays.sort(thetaStars);

        // Bias correction z0
        long below = 0;
        for (double t : thetaStars) if (t < thetaHat) below++;
        double z0 = ProbitFunction.compute(Math.max(1e-10, Math.min(1 - 1e-10, (double) below / B)));

        // Acceleration a via jackknife
        double[] jkEst = new double[n];
        double[] reduced = new double[n - 1];
        for (int i = 0; i < n; i++) {
            int k = 0;
            for (int j = 0; j < n; j++) if (j != i) reduced[k++] = values[j];
            jkEst[i] = estimator.applyAsDouble(reduced);
        }
        double jkMean = 0.0;
        for (double v : jkEst) jkMean += v;
        jkMean /= n;

        double num = 0.0, den = 0.0;
        for (double v : jkEst) {
            double d = jkMean - v;
            num += d * d * d;
            den += d * d;
        }
        double a = (den == 0.0) ? 0.0 : num / (6.0 * Math.pow(den, 1.5));

        // Corrected quantile levels
        double alpha = (1.0 - confidenceLevel) / 2.0;
        double zAlpha = ProbitFunction.compute(alpha);
        double zAlphaHi = ProbitFunction.compute(1.0 - alpha);

        double alpha1 = normalCdf(z0 + (z0 + zAlpha) / (1.0 - a * (z0 + zAlpha)));
        double alpha2 = normalCdf(z0 + (z0 + zAlphaHi) / (1.0 - a * (z0 + zAlphaHi)));

        int lo = (int) Math.max(0, Math.min(B - 1, Math.floor(alpha1 * B)));
        int hi = (int) Math.max(0, Math.min(B - 1, Math.floor(alpha2 * B)));

        return new Interval(thetaStars[lo], thetaStars[hi], confidenceLevel);
    }

    /** Standard normal CDF via rational approximation (Abramowitz & Stegun 26.2.17). */
    private static double normalCdf(double x) {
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
