package com.gugas749.abysscore.api.cinematic;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class KeyframesTest {
    private static final float EPS = 1.0E-5f;



    @Test
    void constantHoldsEverywhere() {
        Keyframes k = Keyframes.of(0.5f);
        assertEquals(0.5f, k.get(-10), EPS);
        assertEquals(0.5f, k.get(0), EPS);
        assertEquals(0.5f, k.get(1000), EPS);
        assertEquals(Float.MAX_VALUE, k.zeroAfter());
    }

    @Test
    void linearAndHoldsAtTheEnds() {
        Keyframes k = Keyframes.start(0).to(10, 1).to(20, 0).build();
        assertEquals(0f, k.get(-5), EPS);
        assertEquals(0.5f, k.get(5), EPS);
        assertEquals(1f, k.get(10), EPS);
        assertEquals(0.5f, k.get(15), EPS);
        assertEquals(0f, k.get(25), EPS);
        assertEquals(20f, k.end(), EPS);
        assertEquals(1f, k.max(), EPS);
    }

    @Test
    void easesShapeTheWayIn() {
        Keyframes smooth = Keyframes.start(0).to(10, 1, Ease.SMOOTH).build();
        assertEquals(0.5f, smooth.get(5), EPS);              // symmetric
        assertEquals(0.028f, smooth.get(1), 1.0E-3f);        // slow start
        Keyframes step = Keyframes.start(0).to(10, 1, Ease.STEP).build();
        assertEquals(0f, step.get(9.9f), EPS);
        assertEquals(1f, step.get(10), EPS);
        Keyframes out = Keyframes.start(0).to(10, 1, Ease.OUT).build();
        assertEquals(0.875f, out.get(5), EPS);               // 1 - 0.5^3
    }

    @Test
    void windowRisesHoldsAndFalls() {
        Keyframes w = Keyframes.window(10, 100, 10, 20, 0.12f);
        assertEquals(0f, w.get(5), EPS);
        assertEquals(0.06f, w.get(15), EPS);
        assertEquals(0.12f, w.get(50), EPS);
        assertEquals(0.12f, w.get(80), EPS);
        assertEquals(0f, w.get(100), EPS);
        assertEquals(100f, w.zeroAfter(), EPS);
    }

    @Test
    void pulsePeaksThenDecays() {
        Keyframes p = Keyframes.pulse(50, 1f, 2, 10);
        assertEquals(0f, p.get(49), EPS);
        assertEquals(1f, p.get(52), EPS);
        assertEquals(0f, p.get(62), EPS);
        assertEquals(62f, p.zeroAfter(), EPS);
    }

    @Test
    void zeroAfterFindsTheLastNonZeroSpan() {
        Keyframes k = Keyframes.start(0).to(10, 1).to(30, 1).to(40, 0).hold(90).build();
        assertEquals(40f, k.zeroAfter(), EPS);
        assertEquals(0f, Keyframes.of(0).zeroAfter(), EPS);
    }

    @Test
    void ticksMustNotGoBackwards() {
        assertThrows(IllegalArgumentException.class, () -> Keyframes.start(0).to(10, 1).to(5, 0));
    }
}
