package io.sentinel.sre.domain.analysis;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class BootstrapBCaTest {

    @Test
    void same_seed_produces_same_interval() {
        double[] data = new double[200];
        for (int i = 0; i < 200; i++) data[i] = i * 0.5;

        BootstrapBCa.Interval ci1 = BootstrapBCa.compute(data, d -> EmpiricalQuantile.of(d, 0.95), 500, 0.95, 42L);
        BootstrapBCa.Interval ci2 = BootstrapBCa.compute(data, d -> EmpiricalQuantile.of(d, 0.95), 500, 0.95, 42L);

        assertEquals(ci1.lower(), ci2.lower(), 0.0);
        assertEquals(ci1.upper(), ci2.upper(), 0.0);
    }

    @Test
    void ci_is_ordered() {
        double[] data = new double[500];
        for (int i = 0; i < 500; i++) data[i] = i * 0.2;
        BootstrapBCa.Interval ci = BootstrapBCa.compute(data, d -> EmpiricalQuantile.of(d, 0.9), 500, 0.95, 1L);
        assertTrue(ci.lower() <= ci.upper());
    }

    @Test
    void ci_contains_true_quantile_for_large_sample() {
        // Large sample where the true p95 ≈ 95 (uniform [0,100])
        double[] data = new double[2000];
        for (int i = 0; i < 2000; i++) data[i] = i * 100.0 / 2000.0;
        double trueQ = 95.0;
        BootstrapBCa.Interval ci = BootstrapBCa.compute(data, d -> EmpiricalQuantile.of(d, 0.95), 1000, 0.95, 7L);
        assertTrue(ci.lower() <= trueQ && trueQ <= ci.upper(),
                "CI [" + ci.lower() + ", " + ci.upper() + "] should contain " + trueQ);
    }

    @Test
    void confidence_level_stored() {
        double[] data = {1, 2, 3, 4, 5};
        BootstrapBCa.Interval ci = BootstrapBCa.compute(data, d -> EmpiricalQuantile.of(d, 0.5), 200, 0.90, 0L);
        assertEquals(0.90, ci.level(), 1e-10);
    }
}
