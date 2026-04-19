package io.sentinel.sre.domain.analysis;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class DescriptiveStatsTest {

    @Test
    void known_mean_and_variance() {
        double[] data = {2, 4, 4, 4, 5, 5, 7, 9}; // textbook example
        DescriptiveStats s = DescriptiveStats.compute(data);
        assertEquals(8, s.n());
        assertEquals(5.0, s.mean(), 1e-10);
        // population variance = 4.0; Bessel-corrected = 4.0*8/7 ≈ 4.571
        assertEquals(4.0 * 8.0 / 7.0, s.variance(), 1e-10);
        assertEquals(Math.sqrt(4.0 * 8.0 / 7.0), s.stdDev(), 1e-10);
    }

    @Test
    void symmetric_distribution_has_zero_skewness() {
        double[] sym = {-3, -2, -1, 0, 1, 2, 3};
        DescriptiveStats s = DescriptiveStats.compute(sym);
        assertEquals(0.0, s.skewness(), 1e-10);
    }

    @Test
    void percentiles_present() {
        double[] data = new double[1000];
        for (int i = 0; i < 1000; i++) data[i] = i + 1;
        DescriptiveStats s = DescriptiveStats.compute(data);
        assertNotNull(s.percentiles().get(0.50));
        assertNotNull(s.percentiles().get(0.99));
        assertTrue(s.percentiles().get(0.50) < s.percentiles().get(0.99));
    }

    @Test
    void single_element_does_not_throw() {
        DescriptiveStats s = DescriptiveStats.compute(new double[]{42.0});
        assertEquals(1, s.n());
        assertEquals(42.0, s.mean());
        assertEquals(0.0, s.variance());
    }
}
