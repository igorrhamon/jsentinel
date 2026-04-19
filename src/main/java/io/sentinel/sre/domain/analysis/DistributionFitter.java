package io.sentinel.sre.domain.analysis;

/** SPI: fit a probability distribution to a sample of metric values. */
public interface DistributionFitter {
    FittedDistribution fit(double[] values);
}
