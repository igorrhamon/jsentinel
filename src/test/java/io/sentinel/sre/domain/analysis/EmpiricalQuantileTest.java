package io.sentinel.sre.domain.analysis;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class EmpiricalQuantileTest {

    private static final double[] SORTED_10 = {1, 2, 3, 4, 5, 6, 7, 8, 9, 10};

    @Test
    void p0_returns_minimum() {
        assertEquals(1.0, EmpiricalQuantile.compute(SORTED_10, 0.0));
    }

    @Test
    void p1_returns_maximum() {
        assertEquals(10.0, EmpiricalQuantile.compute(SORTED_10, 1.0));
    }

    @Test
    void p50_interpolates() {
        // type-7: h = 9*0.5+1 = 5.5 → 5 + 0.5*(6-5) = 5.5
        assertEquals(5.5, EmpiricalQuantile.compute(SORTED_10, 0.5), 1e-10);
    }

    @Test
    void single_element() {
        double[] one = {42.0};
        assertEquals(42.0, EmpiricalQuantile.compute(one, 0.5));
        assertEquals(42.0, EmpiricalQuantile.compute(one, 0.99));
    }

    @Test
    void empty_throws() {
        assertThrows(IllegalArgumentException.class, () -> EmpiricalQuantile.compute(new double[0], 0.5));
    }

    @Test
    void of_sorts_before_computing() {
        double[] unsorted = {10, 1, 5, 3, 7};
        double q = EmpiricalQuantile.of(unsorted, 0.5);
        assertEquals(5.0, q, 1e-10);
    }
}
