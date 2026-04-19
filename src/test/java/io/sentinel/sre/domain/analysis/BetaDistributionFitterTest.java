package io.sentinel.sre.domain.analysis;

import io.sentinel.sre.application.analysis.BetaDistributionFitter;
import org.junit.jupiter.api.Test;

import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

class BetaDistributionFitterTest {

    private final BetaDistributionFitter fitter = new BetaDistributionFitter();

    @Test
    void recovers_beta_parameters_approximately() {
        // Generate samples from Beta(2, 5) via inverse CDF (accept-reject for simplicity)
        // Use a large sample to recover parameters
        int n = 5000;
        double[] samples = generateBetaSamples(2.0, 5.0, n, 42L);
        FittedDistribution fit = fitter.fit(samples);

        assertEquals(DistributionType.BETA, fit.type());
        double alpha = fit.parameters().get("alpha");
        double beta = fit.parameters().get("beta");
        // Ratio alpha/(alpha+beta) should be close to 2/(2+5) = 0.286
        double fittedMean = alpha / (alpha + beta);
        assertEquals(0.286, fittedMean, 0.02);
    }

    @Test
    void zero_variance_data_falls_back_to_empirical() {
        // All values identical → variance=0 → overdispersed path
        double[] flat = new double[100];
        java.util.Arrays.fill(flat, 0.5);
        FittedDistribution fit = fitter.fit(flat);
        assertEquals(DistributionType.EMPIRICAL, fit.type());
        assertTrue(fit.warnings().contains("OVERDISPERSED"));
    }

    @Test
    void cdf_and_quantile_are_inverse() {
        double[] samples = generateBetaSamples(3.0, 7.0, 2000, 1L);
        FittedDistribution fit = fitter.fit(samples);
        if (fit.type() == DistributionType.BETA) {
            double p = 0.8;
            double q = fit.quantile(p);
            double back = fit.cdfAt(q);
            assertEquals(p, back, 0.01);
        }
    }

    /** Simple Beta sampler using Johnk's method. */
    private double[] generateBetaSamples(double alpha, double beta, int n, long seed) {
        Random rng = new Random(seed);
        double[] out = new double[n];
        for (int i = 0; i < n; i++) {
            double u, v;
            do {
                u = Math.pow(rng.nextDouble(), 1.0 / alpha);
                v = Math.pow(rng.nextDouble(), 1.0 / beta);
            } while (u + v > 1.0);
            out[i] = u / (u + v);
        }
        return out;
    }
}
