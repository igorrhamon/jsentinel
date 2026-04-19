package io.sentinel.sre.domain.analysis;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ProbitFunctionTest {

    @Test
    void median_is_zero() {
        assertEquals(0.0, ProbitFunction.compute(0.5), 1e-6);
    }

    @Test
    void p975_is_196() {
        assertEquals(1.96, ProbitFunction.compute(0.975), 0.001);
    }

    @Test
    void p025_is_negative_196() {
        assertEquals(-1.96, ProbitFunction.compute(0.025), 0.001);
    }

    @Test
    void symmetry() {
        double p = 0.1;
        assertEquals(-ProbitFunction.compute(1 - p), ProbitFunction.compute(p), 1e-9);
    }

    @Test
    void far_tail_p001() {
        assertTrue(ProbitFunction.compute(0.001) < -3.0);
    }

    @Test
    void invalid_bounds_throw() {
        assertThrows(IllegalArgumentException.class, () -> ProbitFunction.compute(0.0));
        assertThrows(IllegalArgumentException.class, () -> ProbitFunction.compute(1.0));
    }
}
