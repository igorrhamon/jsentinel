package io.sentinel.sre.domain.analysis;

/**
 * Φ⁻¹(p) — standard normal quantile function.
 * Acklam's rational approximation; max error < 1.5×10⁻⁹.
 * Reference: Peter Acklam, "An algorithm for computing the inverse normal cumulative distribution function" (2002).
 */
public final class ProbitFunction {

    private static final double P_LOW  = 0.02425;
    private static final double P_HIGH = 1.0 - P_LOW;

    // Central region coefficients (numerator degree 5, denominator degree 5)
    private static final double[] A = {
        -3.969683028665376e+01,  2.209460984245205e+02,
        -2.759285104469687e+02,  1.383577518672690e+02,
        -3.066479806614716e+01,  2.506628277459239e+00
    };
    private static final double[] B = {
        -5.447609879822406e+01,  1.615858368580409e+02,
        -1.556989798598866e+02,  6.680131188771972e+01,
        -1.328068155288572e+01
    };

    // Tail region coefficients
    private static final double[] C = {
        -7.784894002430293e-03, -3.223964580411365e-01,
        -2.400758277161838e+00, -2.549732539343734e+00,
         4.374664141464968e+00,  2.938163982698783e+00
    };
    private static final double[] D = {
        7.784695709041462e-03,  3.223907451745094e-01,
        2.445134137142996e+00,  3.754408661907416e+00
    };

    private ProbitFunction() {}

    public static double compute(double p) {
        if (p <= 0.0 || p >= 1.0) throw new IllegalArgumentException("p must be in (0,1): " + p);

        if (p < P_LOW) {
            double q = Math.sqrt(-2.0 * Math.log(p));
            return tailApprox(q);
        } else if (p <= P_HIGH) {
            double q = p - 0.5;
            double r = q * q;
            return centralApprox(q, r);
        } else {
            double q = Math.sqrt(-2.0 * Math.log(1.0 - p));
            return -tailApprox(q);
        }
    }

    /** Rational approximation for the central region. */
    private static double centralApprox(double q, double r) {
        double num = horner(A, r) * q;
        double den = horner(B, r) * r + 1.0;
        return num / den;
    }

    /** Rational approximation for the tail region. */
    private static double tailApprox(double q) {
        return horner(C, q) / (horner(D, q) * q + 1.0);
    }

    /** Horner's method: c[0]*x^(n-1) + c[1]*x^(n-2) + ... + c[n-1] */
    private static double horner(double[] c, double x) {
        double v = c[0];
        for (int i = 1; i < c.length; i++) v = v * x + c[i];
        return v;
    }
}
