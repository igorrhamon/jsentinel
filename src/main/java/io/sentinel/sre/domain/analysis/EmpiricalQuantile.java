package io.sentinel.sre.domain.analysis;

import java.util.Arrays;

/** Type-7 interpolated quantile (R / NumPy default). */
public final class EmpiricalQuantile {

    private EmpiricalQuantile() {}

    /**
     * @param sorted ascending-sorted copy of the sample (not modified)
     * @param p      probability in [0, 1]
     */
    public static double compute(double[] sorted, double p) {
        if (sorted.length == 0) throw new IllegalArgumentException("Empty sample");
        if (p < 0.0 || p > 1.0) throw new IllegalArgumentException("p must be in [0,1]: " + p);
        int n = sorted.length;
        if (n == 1) return sorted[0];
        double h = (n - 1) * p;
        int lo = (int) Math.floor(h);
        int hi = Math.min(lo + 1, n - 1);
        return sorted[lo] + (h - lo) * (sorted[hi] - sorted[lo]);
    }

    /** Convenience: sort then compute. */
    public static double of(double[] values, double p) {
        double[] s = Arrays.copyOf(values, values.length);
        Arrays.sort(s);
        return compute(s, p);
    }
}
