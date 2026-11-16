package com.gugas749.abysscore.api.gui.hud;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class HudLayoutMathTest {

    @Test
    void scaleIsClampedAndSnappedToTheStep() {
        assertEquals(1.05f, HudLayoutMath.snapToStep(1.07f, 0.5f, 2f, 0.05f), 1e-5);
        assertEquals(0.5f, HudLayoutMath.snapToStep(0.1f, 0.5f, 2f, 0.05f), 1e-5);
        assertEquals(3f, HudLayoutMath.snapToStep(7f, 0.5f, 3f, 0.1f), 1e-5);
        assertEquals(1.37f, HudLayoutMath.snapToStep(1.37f, 0.5f, 2f, 0f), 1e-5, "step 0 = no snapping");
    }

    @Test
    void snapMovesTheNearestEdgeOntoALineAndReportsTheGuide() {
        // A 20 px span starting at 98: its middle (108) is 2 px from the line at 110
        HudLayoutMath.Snap snap = HudLayoutMath.snap(98, 20, List.of(4f, 110f), 4);
        assertEquals(100, snap.start(), 1e-5);
        assertEquals(110f, snap.guide());
    }

    @Test
    void noLineInRangeMeansNoSnap() {
        HudLayoutMath.Snap snap = HudLayoutMath.snap(50, 10, List.of(4f, 200f), 4);
        assertEquals(50, snap.start(), 1e-5);
        assertNull(snap.guide());
    }

    @Test
    void cycleStepsBothWaysAndWraps() {
        assertEquals(2, HudLayoutMath.cycleIndex(1, 3, 1));
        assertEquals(0, HudLayoutMath.cycleIndex(2, 3, 1));
        assertEquals(2, HudLayoutMath.cycleIndex(0, 3, -1));
        assertEquals(0, HudLayoutMath.cycleIndex(-1, 3, -1), "an unknown current value goes to the first");
        assertThrows(IllegalArgumentException.class, () -> HudLayoutMath.cycleIndex(0, 0, 1));
    }

    @Test
    void sliderMapsTheTrackToStepsWithinRange() {
        assertEquals((1f - 0.5f) / 1.5f, HudLayoutMath.sliderFraction(1f, 0.5f, 2f), 1e-5);
        assertEquals(0f, HudLayoutMath.sliderFraction(0.1f, 0.5f, 2f), 1e-5);
        assertEquals(2f, HudLayoutMath.sliderValue(1.4f, 0.5f, 2f, 0.05f), 1e-5);
        assertEquals(1f, HudLayoutMath.sliderValue(0.333f, 0.5f, 2f, 0.05f), 1e-5);   // 0.9995 -> 1.0
        assertEquals(0.5f, HudLayoutMath.sliderValue(-3f, 0.5f, 2f, 0.05f), 1e-5);
    }
}
