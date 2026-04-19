package io.sentinel.sre.domain.analysis;

import io.sentinel.sre.application.analysis.LogNormalDistributionFitter;
import org.junit.jupiter.api.Test;

import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

class LogNormalDistributionFitterTest {

    private final LogNormalDistributionFitter fitter = new LogNormalDistributionFitter();

    @Test
    void recovers_lognormal_parameters() {
        double muY = 5.2, sigmaY = 0.3;
        double[] samples = generateLogNormalSamples(muY, sigmaY, 3000, 99L);
        FittedDistribution fit = fitter.fit(samples);

        assertEquals(DistributionType.LOG_NORMAL, fit.type());
        assertEquals(muY, fit.parameters().get("muY"), 0.05);
        assertEquals(sigmaY, fit.parameters().get("sigmaY"), 0.05);
    }

    @Test
    void median_equals_exp_mu() {
        double muY = 5.0;
        double[] samples = generateLogNormalSamples(muY, 0.2, 2000, 7L);
        FittedDistribution fit = fitter.fit(samples);
        if (fit.type() == DistributionType.LOG_NORMAL) {
            double median = fit.quantile(0.5);
            assertEquals(Math.exp(muY), median, Math.exp(muY) * 0.02);
        }
    }

    @Test
    void non_positive_values_excluded_with_warning() {
        double[] mixed = {-1.0, 0.0, 100.0, 200.0, 150.0, 180.0, 120.0};
        FittedDistribution fit = fitter.fit(mixed);
        assertTrue(fit.warnings().contains("NON_POSITIVE_EXCLUDED"));
    }

    private double[] generateLogNormalSamples(double mu, double sigma, int n, long seed) {
        Random rng = new Random(seed);
        double[] out = new double[n];
        for (int i = 0; i < n; i++) {
            // Box-Muller
            double u1 = rng.nextDouble(), u2 = rng.nextDouble();
            double z = Math.sqrt(-2 * Math.log(u1)) * Math.cos(2 * Math.PI * u2);
            out[i] = Math.exp(mu + sigma * z);
        }
        return out;
    }
}
